package com.materialapps.calc.data

import com.materialapps.calc.engine.AngleUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppSettingsTest {

    private class InMemoryPrefs : PrefsStore {
        val strings = mutableMapOf<String, String>()
        val ints = mutableMapOf<String, Int>()
        val booleans = mutableMapOf<String, Boolean>()

        override fun getString(key: String): String? = strings[key]
        override fun getInt(key: String): Int? = ints[key]
        override fun getBoolean(key: String): Boolean? = booleans[key]
        override fun putString(key: String, value: String) {
            strings[key] = value
        }

        override fun putInt(key: String, value: Int) {
            ints[key] = value
        }

        override fun putBoolean(key: String, value: Boolean) {
            booleans[key] = value
        }
    }

    private val expectedKeys = setOf(
        "theme_seed",
        "dynamic_color",
        "dark_mode",
        "theme_preset",
        "scientific_default",
        "angle_unit",
        "decimal_separator",
        "grouping",
        "haptics",
        "app_locale",
        "memory_value",
        "ans_value",
    )

    @Test
    fun defaultsMatchSpec() {
        val defaults = AppSettings()
        assertEquals(0xFFFFC107.toInt(), defaults.themeSeedArgb)
        assertEquals(true, defaults.dynamicColor)
        assertEquals(DarkMode.SYSTEM, defaults.darkMode)
        assertEquals(-1, defaults.themePreset)
        assertEquals(false, defaults.scientificDefault)
        assertEquals(AngleUnit.DEG, defaults.angleUnit)
        assertEquals(DecimalSeparatorSetting.AUTO, defaults.decimalSeparator)
        assertEquals(true, defaults.grouping)
        assertEquals(true, defaults.haptics)
        assertEquals("", defaults.appLocale)
        assertEquals("0", defaults.memoryValue)
        assertEquals("", defaults.ansValue)
    }

    @Test
    fun readFromEmptyStoreReturnsDefaults() {
        val prefs = InMemoryPrefs()
        assertEquals(AppSettings(), SettingsMapper.read(prefs))
        assertNull(prefs.strings[SettingsKeys.HISTORY_JSON])
    }

    @Test
    fun keyConstantsMatchSpecNames() {
        assertEquals("theme_seed", SettingsKeys.THEME_SEED)
        assertEquals("dynamic_color", SettingsKeys.DYNAMIC_COLOR)
        assertEquals("dark_mode", SettingsKeys.DARK_MODE)
        assertEquals("theme_preset", SettingsKeys.THEME_PRESET)
        assertEquals("scientific_default", SettingsKeys.SCIENTIFIC_DEFAULT)
        assertEquals("angle_unit", SettingsKeys.ANGLE_UNIT)
        assertEquals("decimal_separator", SettingsKeys.DECIMAL_SEPARATOR)
        assertEquals("grouping", SettingsKeys.GROUPING)
        assertEquals("haptics", SettingsKeys.HAPTICS)
        assertEquals("app_locale", SettingsKeys.APP_LOCALE)
        assertEquals("history_json", SettingsKeys.HISTORY_JSON)
        assertEquals("memory_value", SettingsKeys.MEMORY_VALUE)
        assertEquals("ans_value", SettingsKeys.ANS_VALUE)
    }

    @Test
    fun writeThenReadRoundTripNonDefaults() {
        val prefs = InMemoryPrefs()
        val settings = AppSettings(
            themeSeedArgb = 0xFF112233.toInt(),
            dynamicColor = false,
            darkMode = DarkMode.DARK,
            themePreset = 7,
            scientificDefault = true,
            angleUnit = AngleUnit.RAD,
            decimalSeparator = DecimalSeparatorSetting.COMMA,
            grouping = false,
            haptics = false,
            appLocale = "de",
            memoryValue = "1.5",
            ansValue = "2.5E-12",
        )
        SettingsMapper.write(prefs, settings)
        assertEquals(settings, SettingsMapper.read(prefs))
    }

    @Test
    fun writeUsesExactKeyNamesAndTypedValues() {
        val prefs = InMemoryPrefs()
        val settings = AppSettings(
            themeSeedArgb = 0xFF112233.toInt(),
            dynamicColor = false,
            darkMode = DarkMode.LIGHT,
            themePreset = 3,
            scientificDefault = true,
            angleUnit = AngleUnit.RAD,
            decimalSeparator = DecimalSeparatorSetting.COMMA,
            grouping = false,
            haptics = false,
            appLocale = "ja",
            memoryValue = "42",
            ansValue = "3.14",
        )
        SettingsMapper.write(prefs, settings)

        val allKeys = prefs.strings.keys + prefs.ints.keys + prefs.booleans.keys
        assertEquals(expectedKeys, allKeys)
        assertEquals(12, allKeys.size)

        assertEquals(0xFF112233.toInt(), prefs.ints["theme_seed"])
        assertEquals(false, prefs.booleans["dynamic_color"])
        assertEquals("light", prefs.strings["dark_mode"])
        assertEquals(3, prefs.ints["theme_preset"])
        assertEquals(true, prefs.booleans["scientific_default"])
        assertEquals("RAD", prefs.strings["angle_unit"])
        assertEquals("comma", prefs.strings["decimal_separator"])
        assertEquals(false, prefs.booleans["grouping"])
        assertEquals(false, prefs.booleans["haptics"])
        assertEquals("ja", prefs.strings["app_locale"])
        assertEquals("42", prefs.strings["memory_value"])
        assertEquals("3.14", prefs.strings["ans_value"])
    }

    @Test
    fun enumStorageStringsMatchSpec() {
        val prefs = InMemoryPrefs()
        SettingsMapper.write(prefs, AppSettings())
        assertEquals("system", prefs.strings["dark_mode"])
        assertEquals("DEG", prefs.strings["angle_unit"])
        assertEquals("auto", prefs.strings["decimal_separator"])

        SettingsMapper.write(prefs, AppSettings(darkMode = DarkMode.DARK))
        assertEquals("dark", prefs.strings["dark_mode"])
        SettingsMapper.write(prefs, AppSettings(darkMode = DarkMode.LIGHT))
        assertEquals("light", prefs.strings["dark_mode"])
        SettingsMapper.write(prefs, AppSettings(angleUnit = AngleUnit.RAD))
        assertEquals("RAD", prefs.strings["angle_unit"])
        SettingsMapper.write(prefs, AppSettings(decimalSeparator = DecimalSeparatorSetting.POINT))
        assertEquals("point", prefs.strings["decimal_separator"])
        SettingsMapper.write(prefs, AppSettings(decimalSeparator = DecimalSeparatorSetting.COMMA))
        assertEquals("comma", prefs.strings["decimal_separator"])
    }

    @Test
    fun allEnumValuesRoundTrip() {
        for (mode in DarkMode.entries) {
            val prefs = InMemoryPrefs()
            val settings = AppSettings().copy(darkMode = mode)
            SettingsMapper.write(prefs, settings)
            assertEquals(settings, SettingsMapper.read(prefs))
        }
        for (unit in AngleUnit.entries) {
            val prefs = InMemoryPrefs()
            val settings = AppSettings().copy(angleUnit = unit)
            SettingsMapper.write(prefs, settings)
            assertEquals(settings, SettingsMapper.read(prefs))
        }
        for (separator in DecimalSeparatorSetting.entries) {
            val prefs = InMemoryPrefs()
            val settings = AppSettings().copy(decimalSeparator = separator)
            SettingsMapper.write(prefs, settings)
            assertEquals(settings, SettingsMapper.read(prefs))
        }
    }

    @Test
    fun readStoredEnumStringsDirectly() {
        val prefs = InMemoryPrefs()
        prefs.strings["dark_mode"] = "light"
        assertEquals(DarkMode.LIGHT, SettingsMapper.read(prefs).darkMode)
        prefs.strings["dark_mode"] = "dark"
        assertEquals(DarkMode.DARK, SettingsMapper.read(prefs).darkMode)
        prefs.strings["angle_unit"] = "RAD"
        assertEquals(AngleUnit.RAD, SettingsMapper.read(prefs).angleUnit)
        prefs.strings["decimal_separator"] = "point"
        assertEquals(DecimalSeparatorSetting.POINT, SettingsMapper.read(prefs).decimalSeparator)
        prefs.strings["decimal_separator"] = "comma"
        assertEquals(DecimalSeparatorSetting.COMMA, SettingsMapper.read(prefs).decimalSeparator)
    }

    @Test
    fun unknownEnumStringsFallBackToDefaults() {
        val prefs = InMemoryPrefs()
        prefs.strings["dark_mode"] = "neon"
        prefs.strings["angle_unit"] = "GRAD"
        prefs.strings["decimal_separator"] = "dot"
        val read = SettingsMapper.read(prefs)
        assertEquals(DarkMode.SYSTEM, read.darkMode)
        assertEquals(AngleUnit.DEG, read.angleUnit)
        assertEquals(DecimalSeparatorSetting.AUTO, read.decimalSeparator)

        // Case and empty values are not valid stored enum strings.
        prefs.strings["dark_mode"] = "DARK"
        prefs.strings["angle_unit"] = "deg"
        prefs.strings["decimal_separator"] = ""
        val readAgain = SettingsMapper.read(prefs)
        assertEquals(DarkMode.SYSTEM, readAgain.darkMode)
        assertEquals(AngleUnit.DEG, readAgain.angleUnit)
        assertEquals(DecimalSeparatorSetting.AUTO, readAgain.decimalSeparator)
    }

    @Test
    fun wrongTypedValuesFallBackToDefaults() {
        val prefs = InMemoryPrefs()
        prefs.strings["theme_seed"] = "not-an-int"
        prefs.strings["dynamic_color"] = "true"
        prefs.strings["theme_preset"] = "7"
        prefs.strings["scientific_default"] = "yes"
        prefs.ints["grouping"] = 1
        prefs.ints["haptics"] = 0
        // Enum keys stored via a wrong type are invisible to getString.
        prefs.ints["dark_mode"] = 1
        prefs.booleans["angle_unit"] = true
        val defaults = AppSettings()
        assertEquals(defaults, SettingsMapper.read(prefs))
    }

    @Test
    fun writeDoesNotTouchHistoryJson() {
        val prefs = InMemoryPrefs()
        prefs.strings["history_json"] = "[{\"e\":\"1\",\"r\":\"1\",\"v\":\"1\",\"t\":1}]"

        SettingsMapper.write(
            prefs,
            AppSettings(
                dynamicColor = false,
                darkMode = DarkMode.DARK,
                themePreset = 9,
                angleUnit = AngleUnit.RAD,
                decimalSeparator = DecimalSeparatorSetting.POINT,
                grouping = false,
                haptics = false,
                appLocale = "ar",
                memoryValue = "7",
                ansValue = "",
            ),
        )

        assertEquals("[{\"e\":\"1\",\"r\":\"1\",\"v\":\"1\",\"t\":1}]", prefs.strings["history_json"])
        val allKeys = prefs.strings.keys + prefs.ints.keys + prefs.booleans.keys
        assertEquals(expectedKeys + "history_json", allKeys)
        assertEquals(13, allKeys.size)
    }
}
