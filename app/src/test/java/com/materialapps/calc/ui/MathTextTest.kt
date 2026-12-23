package com.materialapps.calc.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MathTextTest {

    @Test
    fun characterCodesAreUnicodeIsolates() {
        assertEquals(0x2066, LRI.code)
        assertEquals(0x2069, PDI.code)
    }

    @Test
    fun emptyTextIsUnchanged() {
        assertEquals("", isolateLtr(""))
    }

    @Test
    fun simpleMathIsWrappedInLtrIsolate() {
        assertEquals("\u20662+3\u2069", isolateLtr("2+3"))
    }

    @Test
    fun alreadyIsolatedTextIsUnchanged() {
        val wrapped = "\u20662+3\u2069"
        assertEquals(wrapped, isolateLtr(wrapped))
    }

    @Test
    fun unicodeMathTextIsIsolatedAroundRawContent() {
        val text = "sin⁻¹(π) = 1.5708"
        assertEquals("\u2066$text\u2069", isolateLtr(text))
    }

    @Test
    fun isolationIsIdempotent() {
        val once = isolateLtr("-12.5×10⁻³")
        val twice = isolateLtr(once)
        assertEquals(once, twice)
        assertSame(once, twice)
    }

    @Test
    fun textWithStrayIsolatesIsWrappedAsNewIsolate() {
        val stray = "1\u20692"
        assertEquals("\u2066$stray\u2069", isolateLtr(stray))
    }

    @Test
    fun nestedBalancedWrapIsTreatedAsIsolated() {
        val nested = "\u20661 + \u20662*3\u2069\u2069"
        assertEquals(nested, isolateLtr(nested))
    }
}
