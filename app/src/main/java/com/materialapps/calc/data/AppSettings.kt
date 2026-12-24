package com.materialapps.calc.data

import androidx.compose.runtime.Immutable
import com.materialapps.calc.engine.AngleUnit

enum class DarkMode { SYSTEM, LIGHT, DARK }

enum class DecimalSeparatorSetting { AUTO, POINT, COMMA }

/** Persistence keys and defaults (spec §10). */
object SettingsKeys {
    const val THEME_SEED = "theme_seed"
    const val DYNAMIC_COLOR = "dynamic_color"
    const val DARK_MODE = "dark_mode"
    const val THEME_PRESET = "theme_preset"
    const val SCIENTIFIC_DEFAULT = "scientific_default"
    const val ANGLE_UNIT = "angle_unit"
    const val DECIMAL_SEPARATOR = "decimal_separator"
    const val GROUPING = "grouping"
    const val HAPTICS = "haptics"
    const val APP_LOCALE = "app_locale"
    const val HISTORY_JSON = "history_json"
    const val MEMORY_VALUE = "memory_value"
    const val ANS_VALUE = "ans_value"
}

/** User settings snapshot (spec §10). [Immutable] for Compose: pure value data. */
@Immutable
data class AppSettings(
    val themeSeedArgb: Int = 0xFFFFC107.toInt(),
    val dynamicColor: Boolean = true,
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val themePreset: Int = -1,
    val scientificDefault: Boolean = false,
    val angleUnit: AngleUnit = AngleUnit.DEG,
    val decimalSeparator: DecimalSeparatorSetting = DecimalSeparatorSetting.AUTO,
    val grouping: Boolean = true,
    val haptics: Boolean = true,
    val appLocale: String = "",
    val memoryValue: String = "0",
    val ansValue: String = "",
)

/** Typed key/value persistence abstraction (backed by SharedPreferences on Android). */
interface PrefsStore {
    fun getString(key: String): String?
    fun getInt(key: String): Int?
    fun getBoolean(key: String): Boolean?
    fun putString(key: String, value: String)
    fun putInt(key: String, value: Int)
    fun putBoolean(key: String, value: Boolean)
}

/**
 * Maps [AppSettings] to and from [PrefsStore] using the exact key names and
 * enum storage strings from spec §10. `history_json` is managed separately by
 * history storage and is never read or written here.
 */
object SettingsMapper {

    fun read(store: PrefsStore): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeSeedArgb = store.getInt(SettingsKeys.THEME_SEED) ?: defaults.themeSeedArgb,
            dynamicColor = store.getBoolean(SettingsKeys.DYNAMIC_COLOR) ?: defaults.dynamicColor,
            darkMode = parseDarkMode(store.getString(SettingsKeys.DARK_MODE)) ?: defaults.darkMode,
            themePreset = store.getInt(SettingsKeys.THEME_PRESET) ?: defaults.themePreset,
            scientificDefault = store.getBoolean(SettingsKeys.SCIENTIFIC_DEFAULT)
                ?: defaults.scientificDefault,
            angleUnit = parseAngleUnit(store.getString(SettingsKeys.ANGLE_UNIT)) ?: defaults.angleUnit,
            decimalSeparator = parseDecimalSeparator(store.getString(SettingsKeys.DECIMAL_SEPARATOR))
                ?: defaults.decimalSeparator,
            grouping = store.getBoolean(SettingsKeys.GROUPING) ?: defaults.grouping,
            haptics = store.getBoolean(SettingsKeys.HAPTICS) ?: defaults.haptics,
            appLocale = store.getString(SettingsKeys.APP_LOCALE) ?: defaults.appLocale,
            memoryValue = store.getString(SettingsKeys.MEMORY_VALUE) ?: defaults.memoryValue,
            ansValue = store.getString(SettingsKeys.ANS_VALUE) ?: defaults.ansValue,
        )
    }

    fun write(store: PrefsStore, settings: AppSettings) {
        store.putInt(SettingsKeys.THEME_SEED, settings.themeSeedArgb)
        store.putBoolean(SettingsKeys.DYNAMIC_COLOR, settings.dynamicColor)
        store.putString(SettingsKeys.DARK_MODE, encodeDarkMode(settings.darkMode))
        store.putInt(SettingsKeys.THEME_PRESET, settings.themePreset)
        store.putBoolean(SettingsKeys.SCIENTIFIC_DEFAULT, settings.scientificDefault)
        store.putString(SettingsKeys.ANGLE_UNIT, encodeAngleUnit(settings.angleUnit))
        store.putString(SettingsKeys.DECIMAL_SEPARATOR, encodeDecimalSeparator(settings.decimalSeparator))
        store.putBoolean(SettingsKeys.GROUPING, settings.grouping)
        store.putBoolean(SettingsKeys.HAPTICS, settings.haptics)
        store.putString(SettingsKeys.APP_LOCALE, settings.appLocale)
        store.putString(SettingsKeys.MEMORY_VALUE, settings.memoryValue)
        store.putString(SettingsKeys.ANS_VALUE, settings.ansValue)
    }

    private fun parseDarkMode(value: String?): DarkMode? = when (value) {
        "system" -> DarkMode.SYSTEM
        "light" -> DarkMode.LIGHT
        "dark" -> DarkMode.DARK
        else -> null
    }

    private fun encodeDarkMode(value: DarkMode): String = when (value) {
        DarkMode.SYSTEM -> "system"
        DarkMode.LIGHT -> "light"
        DarkMode.DARK -> "dark"
    }

    private fun parseAngleUnit(value: String?): AngleUnit? = when (value) {
        "DEG" -> AngleUnit.DEG
        "RAD" -> AngleUnit.RAD
        else -> null
    }

    internal fun encodeAngleUnit(value: AngleUnit): String = when (value) {
        AngleUnit.DEG -> "DEG"
        AngleUnit.RAD -> "RAD"
    }

    private fun parseDecimalSeparator(value: String?): DecimalSeparatorSetting? = when (value) {
        "auto" -> DecimalSeparatorSetting.AUTO
        "point" -> DecimalSeparatorSetting.POINT
        "comma" -> DecimalSeparatorSetting.COMMA
        else -> null
    }

    private fun encodeDecimalSeparator(value: DecimalSeparatorSetting): String = when (value) {
        DecimalSeparatorSetting.AUTO -> "auto"
        DecimalSeparatorSetting.POINT -> "point"
        DecimalSeparatorSetting.COMMA -> "comma"
    }
}
