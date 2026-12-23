package com.materialapps.calc.data

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryMathTest {

    private fun dec(s: String): BigDecimal = BigDecimal(s)

    private val third: BigDecimal =
        BigDecimal.ONE.divide(BigDecimal("3"), MathContext(34, RoundingMode.HALF_EVEN))

    @Test
    fun storeFormatsCanonicalTwelveSignificantDigits() {
        assertEquals("0.333333333333", MemoryMath.store(third))
        assertEquals("0", MemoryMath.store(BigDecimal.ZERO))
        assertEquals("0", MemoryMath.store(dec("-0.0")))
        assertEquals("1.23456789012E14", MemoryMath.store(dec("123456789012345")))
        assertEquals("-1.5", MemoryMath.store(dec("-1.5")))
    }

    @Test
    fun addFromZeroUsesCanonicalRounding() {
        assertEquals("0.333333333333", MemoryMath.add("0", third))
        assertEquals("1", MemoryMath.add("", BigDecimal.ONE))
        assertEquals("0", MemoryMath.add("0", BigDecimal.ZERO))
    }

    @Test
    fun addUsesThirtyFourDigitArithmetic() {
        assertEquals("1.33333333333", MemoryMath.add("1", third))
        assertEquals("100000000001", MemoryMath.add("100000000000", BigDecimal.ONE))
        // 999999999999 + 1 rounds to 12 significant digits as 1E12.
        assertEquals("1E12", MemoryMath.add("999999999999", BigDecimal.ONE))
        assertEquals("1E12", MemoryMath.add("1E12", BigDecimal.ONE))
        assertEquals("-3", MemoryMath.add("2", dec("-5")))
    }

    @Test
    fun subtractUsesThirtyFourDigitArithmetic() {
        assertEquals("0", MemoryMath.subtract("5", dec("5")))
        assertEquals("-0.2", MemoryMath.subtract("0.1", dec("0.3")))
        assertEquals("-3", MemoryMath.subtract("2", dec("5")))
        assertEquals("7", MemoryMath.subtract("2", dec("-5")))
        assertEquals("0.666666666667", MemoryMath.subtract("1", third))
        // Exact difference is 1.000000000014999…9 (35 sig digits); 34-digit
        // HALF_EVEN rounds the trailing 9s back up to 1.000000000015, then
        // canonical 12-digit HALF_EVEN hits an exact tie on the odd digit and
        // rounds up to 1.00000000002.
        assertEquals("1.00000000002", MemoryMath.subtract("1.000000000015", dec("1E-34")))
    }

    @Test
    fun invalidMemoryStringIsTreatedAsZero() {
        assertEquals("1", MemoryMath.add("not-a-number", BigDecimal.ONE))
        assertEquals("1", MemoryMath.add("", BigDecimal.ONE))
        assertEquals("1", MemoryMath.add("1,5", BigDecimal.ONE))
        assertEquals("-2", MemoryMath.subtract("abc", dec("2")))
        assertEquals("0", MemoryMath.add("garbage", BigDecimal.ZERO))
    }

    @Test
    fun isZeroRecognizesZeroAndInvalidValues() {
        assertTrue(MemoryMath.isZero("0"))
        assertTrue(MemoryMath.isZero("0.0"))
        assertTrue(MemoryMath.isZero("-0"))
        assertTrue(MemoryMath.isZero("0E-5"))
        assertTrue(MemoryMath.isZero(""))
        assertTrue(MemoryMath.isZero("garbage"))
        assertFalse(MemoryMath.isZero("1"))
        assertFalse(MemoryMath.isZero("-0.001"))
        assertFalse(MemoryMath.isZero("1E-12"))
    }

    @Test
    fun clearResetsToZero() {
        assertEquals("0", MemoryMath.clear())
        assertTrue(MemoryMath.isZero(MemoryMath.clear()))
    }
}
