package com.materialapps.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePresetsTest {

    /** STYLE.md §1 spectrum order with the shared collection seed values. */
    private val expectedPresets = listOf(
        "lime" to 0xFFCDDC39.toInt(),
        "yellow" to 0xFFFFC107.toInt(),
        "amber" to 0xFFFFB300.toInt(),
        "orange" to 0xFFFB8C00.toInt(),
        "cyan" to 0xFF00BCD4.toInt(),
        "green" to 0xFF4CAF50.toInt(),
        "blue" to 0xFF2196F3.toInt(),
        "teal" to 0xFF009688.toInt(),
        "red" to 0xFFF44336.toInt(),
        "pink" to 0xFFE91E63.toInt(),
        "purple" to 0xFF9C27B0.toInt(),
        "sepia" to 0xFF9C6644.toInt(),
        "olive" to 0xFF6B7F3C.toInt(),
        "ocean" to 0xFF2F6690.toInt(),
        "rose" to 0xFFA34462.toInt(),
        "lavender" to 0xFF7156A8.toInt(),
        "paper" to 0xFFC9A26B.toInt(),
        "moss" to 0xFF8A9A5B.toInt(),
        "slate" to 0xFF607D8B.toInt(),
        "wisteria" to 0xFF9C8AC4.toInt(),
        "sand" to 0xFFC2A878.toInt(),
        "monochrome" to 0xFF6F6B72.toInt(),
    )

    @Test
    fun has22PresetsMatchingStyleOrder() {
        assertEquals(22, expectedPresets.size)
        assertEquals(22, PRESETS_ARGB.size)
        assertEquals(expectedPresets.map { it.second }, PRESETS_ARGB)
    }

    @Test
    fun presetsAreDistinctAndFullyOpaque() {
        assertEquals(PRESETS_ARGB.size, PRESETS_ARGB.toSet().size)
        PRESETS_ARGB.forEach { argb ->
            assertEquals("alpha for preset $argb", 0xFF, (argb ushr 24) and 0xFF)
        }
    }

    @Test
    fun defaultSeedIsYellowAtExpectedIndex() {
        assertEquals(0xFFFFC107.toInt(), DEFAULT_SEED_ARGB)
        assertEquals(1, expectedPresets.indexOfFirst { it.first == "yellow" })
        assertEquals(DEFAULT_SEED_ARGB, PRESETS_ARGB[1])
        assertEquals(1, presetIndexOf(DEFAULT_SEED_ARGB))
    }

    @Test
    fun monochromeIsLast() {
        assertEquals(PRESETS_ARGB.lastIndex, presetIndexOf(MONOCHROME_SEED_ARGB))
        assertEquals(expectedPresets.size - 1, presetIndexOf(MONOCHROME_SEED_ARGB))
        assertEquals(21, PRESETS_ARGB.lastIndex)
        assertEquals(0xFF6F6B72.toInt(), PRESETS_ARGB.last())
    }

    @Test
    fun presetIndexOfMatchesEachPresetAndRejectsUnknownSeeds() {
        PRESETS_ARGB.forEachIndexed { index, argb ->
            assertEquals(index, presetIndexOf(argb))
        }
        assertEquals(-1, presetIndexOf(0xFF123456.toInt()))
        assertEquals(-1, presetIndexOf(0))
        assertEquals(-1, presetIndexOf(0xFFFFC108.toInt()))
        assertTrue(presetIndexOf(0xFF000000.toInt()) == -1)
    }
}
