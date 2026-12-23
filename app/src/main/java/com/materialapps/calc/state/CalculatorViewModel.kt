package com.materialapps.calc.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thin Android layer around [CalculatorReducer]. Holds the single
 * [CalculatorUiState] flow, wires persistence through [PrefsStore], and
 * dispatches every user action synchronously on the caller thread.
 */
class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs: PrefsStore = SharedPrefsStore(application)

    private val _uiState = MutableStateFlow(createInitialState())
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

    private fun createInitialState(): CalculatorUiState {
        val settings = SettingsMapper.read(prefs)
        return CalculatorReducer.initialState(
            settings = settings,
            format = resolveFormat(settings),
            history = HistoryCodec.decode(prefs.getString(SettingsKeys.HISTORY_JSON)),
        )
    }

    private fun resolveFormat(settings: AppSettings): NumberFormatConfig {
        val locale = getApplication<Application>().resources.configuration.locales[0]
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

    private fun update(transform: (CalculatorUiState) -> CalculatorUiState) {
        val old = _uiState.value
        val new = transform(old)
        if (new == old) return
        _uiState.value = new
        persist(old, new)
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
