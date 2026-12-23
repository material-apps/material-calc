package com.materialapps.calc.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Golden boundary, rounding, separator, and raw-contract matrix for
 * [NumberFormatter] (spec §5). All expected strings were cross-checked with
 * BigDecimal-style half-even rounding to 12 significant digits.
 */
class FormatterEdgeCaseTest {

    private fun dec(value: String): BigDecimal = BigDecimal(value)

    private fun fmt(value: String, config: NumberFormatConfig = NumberFormatConfig()): String =
        NumberFormatter.format(dec(value), config)

    private fun canon(value: String): String = NumberFormatter.canonical(dec(value))

    private fun raw(value: String): String = NumberFormatter.canonicalRaw(dec(value))

    @Test
    fun roundingCarriesAndHalfEvenTies() {
        assertEquals("1E12", fmt("999999999999.5"))
        assertEquals("1E12", canon("999999999999.5"))
        assertEquals("999,999,999,999", fmt("999999999999.4"))
        assertEquals("999999999999", canon("999999999999.4"))
        assertEquals("1E13", fmt("9.9999999999995E12"))
        assertEquals("1E13", canon("9.9999999999995E12"))
        assertEquals("0.000000001", fmt("0.0000000009999999999995"))
        assertEquals("0.000000001", canon("0.0000000009999999999995"))

        // Exact half-even ties at 12 significant digits: even keeps, odd rounds up.
        assertEquals("1", fmt("1.000000000005"))
        assertEquals("1.00000000002", fmt("1.000000000015"))
        assertEquals("\u22121", fmt("-1.000000000005"))
        assertEquals("\u22121.00000000002", fmt("-1.000000000015"))
        assertEquals("123,456,789,012", fmt("123456789012.5"))
        assertEquals("123,456,789,014", fmt("123456789013.5"))
    }

    @Test
    fun plainScientificAndGroupingBoundaries() {
        assertEquals("9999", fmt("9999"))
        assertEquals("10,000", fmt("10000"))
        assertEquals("10000", canon("10000"))
        assertEquals("1000", fmt("999.9999999999"))
        assertEquals("1000", canon("999.9999999999"))
        assertEquals("10,000", fmt("9999.9999999999"))
        assertEquals("100,000", fmt("99999.999999999"))
        assertEquals("0.000000001", fmt("1E-9"))
        assertEquals("0.000000001", canon("1E-9"))
        assertEquals("9.99999999999E-10", fmt("9.99999999999E-10"))
        assertEquals("9.99999999999E-10", canon("9.99999999999E-10"))
        assertEquals("1.23456789012E12", fmt("1.23456789012E12"))
        assertEquals("1.23456789012E12", canon("1.23456789012E12"))
        assertEquals("0.00000001", fmt("0.0000000099999999999995"))

        // Negative display uses U+2212; canonical stays ASCII '-' with no grouping.
        assertEquals("\u22121E12", fmt("-999999999999.5"))
        assertEquals("-1E12", canon("-999999999999.5"))
        assertEquals("\u22121,234,567.89", fmt("-1234567.89"))
        assertEquals("-1234567.89", canon("-1234567.89"))
        assertEquals("\u22120.000000001", fmt("-0.000000001"))
        assertEquals("-0.000000001", canon("-0.000000001"))
        assertEquals("\u22121.5E-12", fmt("-1.5e-12"))
        assertEquals("-1.5E-12", canon("-1.5e-12"))

        // Negative zero and zero forms normalize to plain "0" everywhere.
        assertEquals("0", fmt("-0"))
        assertEquals("0", fmt("-0.0"))
        assertEquals("0", canon("-0"))
        assertEquals("0", canon("-0.0"))
        assertEquals("0", raw("-0.0"))
    }

    @Test
    fun separatorConfigurationsAndConflicts() {
        val commaPoint = NumberFormatConfig(
            decimalSeparator = ',',
            grouping = true,
            groupingSeparator = '.',
        )
        assertEquals("1.234.567,89", fmt("1234567.89", commaPoint))
        assertEquals("\u22121.234.567,89", fmt("-1234567.89", commaPoint))

        val conflictComma = NumberFormatConfig(
            decimalSeparator = ',',
            grouping = true,
            groupingSeparator = ',',
        )
        assertEquals("1\u00A0234\u00A0567,89", fmt("1234567.89", conflictComma))
        assertEquals("\u22121\u00A0234\u00A0567,89", fmt("-1234567.89", conflictComma))

        val conflictPoint = NumberFormatConfig(
            decimalSeparator = '.',
            grouping = true,
            groupingSeparator = '.',
        )
        assertEquals("1\u00A0234\u00A0567.89", fmt("1234567.89", conflictPoint))

        assertEquals("1234567.89", fmt("1234567.89", NumberFormatConfig(grouping = false)))
        assertEquals(
            "1234567,89",
            fmt("1234567.89", NumberFormatConfig(decimalSeparator = ',', grouping = false)),
        )
        assertEquals(
            "123456789012",
            fmt("123456789012", NumberFormatConfig(grouping = false)),
        )
        assertEquals("123,456,789,012", fmt("123456789012"))

        // Scientific notation keeps the decimal separator but never groups.
        assertEquals("1,5E-12", fmt("1.5e-12", commaPoint))
        assertEquals("\u22121,5E-12", fmt("-1.5e-12", commaPoint))
        assertEquals("1,5E12", fmt("1.5E12", commaPoint))
        assertEquals("1,2345E15", fmt("1.2345e15", commaPoint))
    }

    @Test
    fun canonicalRawContractAndIdempotence() {
        // 34-digit raw precision is retained; canonical rounds to 12 digits.
        assertEquals(
            "0.3333333333333333333333333333333333",
            raw("0.3333333333333333333333333333333333"),
        )
        assertEquals(
            "0.333333333333",
            canon("0.3333333333333333333333333333333333"),
        )
        assertEquals("1E-9999", raw("1E-9999"))
        assertEquals("1E-999999", raw("1E-999999"))
        assertEquals("1.5E-123456", raw("1.5E-123456"))
        assertEquals("1E1000", raw("1E1000"))
        assertEquals("5", raw("5.0"))
        assertEquals("1.23", raw("1.2300"))
        assertEquals("1.23E12", raw("1.2300E12"))

        val samples = listOf(
            "0",
            "-0.0",
            "0.000000001",
            "9.99999999999E-10",
            "1E-9",
            "1E12",
            "999999999999.5",
            "999999999999.4",
            "9.9999999999995E12",
            "0.0000000009999999999995",
            "1234567.89",
            "-1234567.89",
            "1.5E-12",
            "-1.5E-12",
            "0.3333333333333333333333333333333333",
            "1E-9999",
            "1E-999999",
            "1.5E-123456",
            "1E1000",
            "123456789012.5",
            "5.0",
            "1.2300",
        )
        for (sample in samples) {
            val value = dec(sample)
            val canonical = NumberFormatter.canonical(value)
            val rawValue = NumberFormatter.canonicalRaw(value)
            assertEquals(
                "canonical idempotence for <$sample>",
                canonical,
                NumberFormatter.canonical(dec(canonical)),
            )
            assertEquals(
                "canonicalRaw idempotence for <$sample>",
                rawValue,
                NumberFormatter.canonicalRaw(dec(rawValue)),
            )
        }
    }

    @Test
    fun randomBigDecimalsFormatWithoutThrowing() {
        val random = Random(20261224L)
        val limit = BigDecimal("1e1000")
        repeat(200) { case ->
            val digits = 1 + random.nextInt(34)
            val unscaled = BigInteger(digits * 4, random).add(BigInteger.ONE)
            val signed = if (random.nextBoolean()) unscaled.negate() else unscaled
            val scale = random.nextInt(2001) - 1000
            val value = BigDecimal(signed, scale)

            val formatted = NumberFormatter.format(value)
            val canonical = NumberFormatter.canonical(value)
            val rawValue = NumberFormatter.canonicalRaw(value)
            assertTrue("case $case: empty display for $value", formatted.isNotEmpty())
            assertTrue("case $case: empty canonical for $value", canonical.isNotEmpty())
            assertTrue("case $case: empty raw for $value", rawValue.isNotEmpty())
            if (value.abs() <= limit) {
                // In-bound values are the normal evaluation range; values outside
                // it still must format without throwing.
                assertTrue("case $case: empty in-bound display", formatted.isNotEmpty())
            }
            assertEquals(
                "case $case: canonical not idempotent",
                canonical,
                NumberFormatter.canonical(BigDecimal(canonical)),
            )
            assertEquals(
                "case $case: raw not idempotent",
                rawValue,
                NumberFormatter.canonicalRaw(BigDecimal(rawValue)),
            )
        }
    }
}
