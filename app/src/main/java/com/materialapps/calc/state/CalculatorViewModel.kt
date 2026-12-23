package com.materialapps.calc.state

import android.app.Application
import android.app.LocaleManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import com.materialapps.calc.AppLocale
import com.materialapps.calc.data.AppSettings
import com.materialapps.calc.data.DecimalSeparatorSetting
import com.materialapps.calc.data.HistoryCodec
import com.materialapps.calc.data.HistoryEntry
import com.materialapps.calc.data.PrefsStore
import com.materialapps.calc.data.SettingsKeys
import com.materialapps.calc.data.SettingsMapper
import com.materialapps.calc.data.SharedPrefsStore
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.InputAction
import com.materialapps.calc.engine.NumberFormatConfig
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thin Android layer around [CalculatorReducer]. Holds the single
 * [CalculatorUiState] flow, wires persistence through [PrefsStore], and
 * dispatches every user action synchronously on the caller thread.
 *
 * The default `SavedStateViewModelFactory` supplies the `(Application,
 * SavedStateHandle)` constructor. Session state that preferences do not cover
 * (expression line, preview/result, error) plus the persisted bits are mirrored
 * into [savedStateHandle] via [StateSnapshot] and restored after process death;
 * the display format is always re-derived from preferences and locale.
 */
class CalculatorViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    private val prefs: PrefsStore = SharedPrefsStore(application)

    private val _uiState = MutableStateFlow(restoreState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    fun onAction(action: InputAction) {
        update { CalculatorReducer.onAction(it, action) }
    }

    fun onEquals() {
        update { CalculatorReducer.onEquals(it, System.currentTimeMillis()) }
    }

    fun toggleAngleUnit() {
        update { CalculatorReducer.toggleAngleUnit(it) }
    }

    fun toggleScientific() {
        update { CalculatorReducer.toggleScientific(it) }
    }

    fun toggleInverse() {
        update { CalculatorReducer.toggleInverse(it) }
    }

    fun memoryStore() {
        update { CalculatorReducer.memoryStore(it) }
    }

    fun memoryAdd() {
        update { CalculatorReducer.memoryAdd(it) }
    }

    fun memorySubtract() {
        update { CalculatorReducer.memorySubtract(it) }
    }

    fun memoryRecall() {
        update { CalculatorReducer.memoryRecall(it) }
    }

    fun memoryClear() {
        update { CalculatorReducer.memoryClear(it) }
    }

    fun historySelect(entry: HistoryEntry) {
        update { CalculatorReducer.historySelect(it, entry) }
    }

    fun historyDelete(index: Int) {
        update { CalculatorReducer.historyDelete(it, index) }
    }

    fun historyClear() {
        update { CalculatorReducer.historyClear(it) }
    }

    fun historyImport(entries: List<HistoryEntry>) {
        update { CalculatorReducer.historyRestore(it, entries) }
    }

    fun clearAns() {
        update { CalculatorReducer.clearAns(it) }
    }

    /**
     * Re-reads preferences and refreshes the display format, angle unit, and
     * haptics flag without clobbering the in-session input, history, ANS, or
     * memory. The scientific keypad visibility is a runtime toggle and is left
     * as-is.
     */
    fun reloadSettings() {
        val settings = SettingsMapper.read(prefs)
        val format = resolveFormat(settings)
        update {
            CalculatorReducer.applyFormat(
                it,
                format,
                settings.angleUnit,
                settings.haptics,
            )
        }
    }

    /** Rebuilds defaults from preferences, then layers the process-death snapshot on top. */
    private fun restoreState(): CalculatorUiState {
        val settings = SettingsMapper.read(prefs)
        val format = resolveFormat(settings)
        val base = CalculatorReducer.initialState(
            settings = settings,
            format = format,
            history = HistoryCodec.decode(prefs.getString(SettingsKeys.HISTORY_JSON)),
        )
        val saved = buildMap {
            StateSnapshot.fieldKeys.forEach { key ->
                savedStateHandle.get<String>(StateSnapshot.savedStateKey(key))?.let { put(key, it) }
            }
        }
        val restored = StateSnapshot.decode(saved, format, base)
        if (restored != null) {
            // Keep preferences in sync with the restored snapshot so later
            // reloadSettings (angle unit, ANS, memory, history) cannot clobber it.
            persist(base, restored)
            return restored
        }
        return base
    }

    private fun resolveFormat(settings: AppSettings): NumberFormatConfig {
        val locale = effectiveLocale()
        val symbols = DecimalFormatSymbols.getInstance(locale)
        val decimalSeparator = when (settings.decimalSeparator) {
            DecimalSeparatorSetting.AUTO -> symbols.decimalSeparator
            DecimalSeparatorSetting.POINT -> '.'
            DecimalSeparatorSetting.COMMA -> ','
        }
        val symbolGrouping = symbols.groupingSeparator
        val groupingSeparator = if (symbolGrouping == '\u0000') ',' else symbolGrouping
        return NumberFormatConfig(
            decimalSeparator = decimalSeparator,
            grouping = settings.grouping,
            groupingSeparator = groupingSeparator,
        )
    }

    /**
     * Effective locale for the active UI language. Android 13+ takes the platform
     * [LocaleManager] choice (falling back to the app's system locale); Android 12L
     * and older apply an explicit in-app language by wrapping the activity context,
     * so the stored tag is used because application resources keep the system locale.
     */
    private fun effectiveLocale(): Locale {
        val app = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val platform = app.getSystemService(LocaleManager::class.java)
                ?.applicationLocales
                ?.takeIf { !it.isEmpty }
                ?.get(0)
            if (platform != null) return platform
            return app.resources.configuration.locales[0]
        }
        val tag = AppLocale.selectedTag(app)
        return if (tag == AppLocale.SYSTEM_TAG) {
            app.resources.configuration.locales[0]
        } else {
            Locale.forLanguageTag(tag)
        }
    }

    private fun update(transform: (CalculatorUiState) -> CalculatorUiState) {
        val old = _uiState.value
        val new = transform(old)
        if (new == old) return
        _uiState.value = new
        persist(old, new)
        saveSnapshot(new)
    }

    /** Mirrors the current session snapshot into SavedStateHandle for process-death restore. */
    private fun saveSnapshot(state: CalculatorUiState) {
        val snapshot = StateSnapshot.encode(state)
        StateSnapshot.fieldKeys.forEach { key ->
            val handleKey = StateSnapshot.savedStateKey(key)
            val value = snapshot[key]
            if (value == null) {
                savedStateHandle.remove<String>(handleKey)
            } else {
                savedStateHandle[handleKey] = value
            }
        }
    }

    private fun persist(old: CalculatorUiState, new: CalculatorUiState) {
        if (new.history != old.history) {
            prefs.putString(SettingsKeys.HISTORY_JSON, HistoryCodec.encode(new.history))
        }
        if (new.memoryValue != old.memoryValue) {
            prefs.putString(SettingsKeys.MEMORY_VALUE, new.memoryValue)
        }
        if (new.ansValue != old.ansValue) {
            prefs.putString(SettingsKeys.ANS_VALUE, new.ansValue)
        }
        if (new.angleUnit != old.angleUnit) {
            prefs.putString(SettingsKeys.ANGLE_UNIT, encodeAngleUnit(new.angleUnit))
        }
    }

    private fun encodeAngleUnit(unit: AngleUnit): String = when (unit) {
        AngleUnit.DEG -> "DEG"
        AngleUnit.RAD -> "RAD"
    }
}
