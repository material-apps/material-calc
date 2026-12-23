package com.materialapps.calc.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberFormatterTest {

    private fun dec(s: String): BigDecimal = BigDecimal(s)

    private fun format(value: BigDecimal, config: NumberFormatConfig = NumberFormatConfig()): String =
        NumberFormatter.format(value, config)

    private fun fmt(s: String, config: NumberFormatConfig = NumberFormatConfig()): String =
        format(dec(s), config)

    private fun canon(s: String): String = NumberFormatter.canonical(dec(s))

    private fun raw(s: String): String = NumberFormatter.canonicalRaw(dec(s))

    private fun eval(s: String, unit: AngleUnit = AngleUnit.DEG): BigDecimal {
        val parsed = Parser.parse(s)
        assertTrue("Expected parse success for <$s>: $parsed", parsed is ParseResult.Success)
        val result = Evaluator.evaluate((parsed as ParseResult.Success).expr, unit)
        assertTrue("Expected eval success for <$s>: $result", result is EvalResult.Success)
        return (result as EvalResult.Success).value
    }

    private fun fmtE(s: String, config: NumberFormatConfig = NumberFormatConfig()): String =
        NumberFormatter.format(eval(s), config)

    private fun canonE(s: String): String = NumberFormatter.canonical(eval(s))

    private fun rawE(s: String): String = NumberFormatter.canonicalRaw(eval(s))

    @Test
    fun basicsAndZeroNormalization() {
        assertEquals("0", fmt("0"))
        assertEquals("0", fmt("-0.0"))
        assertEquals("0", fmt("0E5"))
        assertEquals("0", format(dec("-0E-7")))
        assertEquals("1", fmt("1.0"))
        assertEquals("2.5", fmt("2.50"))
        assertEquals("\u22124", fmt("-4"))
        assertEquals("-4", canon("-4"))
        assertEquals("0", raw("-0.0"))
    }

    @Test
    fun twelveSignificantDigitRounding() {
        assertEquals("0.333333333333", fmtE("1÷3"))
        assertEquals("0.666666666667", fmtE("2÷3"))
        assertEquals("0.142857142857", fmtE("1÷7"))
        assertEquals("0.3", fmtE("0.1+0.2"))
        assertEquals("1.41421356237", fmtE("√(2)"))
        assertEquals("0.5", fmtE("sin(30)"))
        assertEquals("1", fmtE("ln(e)"))
    }

    @Test
    fun plainAndScientificThresholds() {
        val plainNoGroup = NumberFormatConfig(grouping = false)
        assertEquals("999999999999", fmt("999999999999", plainNoGroup))
        assertEquals("999,999,999,999", fmt("999999999999"))
        assertEquals("1E12", fmt("999999999999.5"))
        assertEquals("1E12", fmt("1e12"))
        assertEquals("1E15", fmt("1e15"))
        assertEquals("0.000000001", fmt("1e-9"))
        assertEquals("9.99E-10", fmt("9.99e-10"))
        assertEquals("1E-12", fmt("1e-12"))
        assertEquals("1.5E-12", fmt("1.5e-12"))
        assertEquals("0.000000001234", fmt("1.234e-9"))
        assertEquals("1.234E-10", fmt("1.234e-10"))
        assertEquals("7.25741561531E306", fmtE("170!"))
    }

    @Test
    fun grouping() {
        assertEquals("1234", fmt("1234"))
        assertEquals("12,345", fmt("12345"))
        assertEquals("1,234,567.89", fmt("1234567.89"))
        assertEquals(
            "1234567.89",
            fmt("1234567.89", NumberFormatConfig(grouping = false)),
        )
        assertEquals(
            "1.234.567,89",
            fmt(
                "1234567.89",
                NumberFormatConfig(decimalSeparator = ',', groupingSeparator = '.'),
            ),
        )
        val conflict = fmt(
            "1234567.89",
            NumberFormatConfig(decimalSeparator = ',', groupingSeparator = ','),
        )
        assertEquals("1\u00A0234\u00A0567,89", conflict)
        assertTrue(conflict.contains('\u00A0'))
        assertEquals("0.123456", fmt("0.123456"))
        assertEquals("\u22121,234,567.89", fmt("-1234567.89"))
    }

    @Test
    fun scientificFormatting() {
        assertEquals("1.5E12", fmt("1.500E12"))
        assertEquals("1E12", fmt("1E12"))
        assertEquals("\u22121.5E-12", fmt("-1.5e-12"))
        assertEquals("1.2E15", fmt("1.2e15"))
        assertEquals("1,5E-12", fmt("1.5e-12", NumberFormatConfig(decimalSeparator = ',')))
        assertEquals("1.5E12", fmt("1.5E12", NumberFormatConfig(grouping = true)))
    }

    @Test
    fun canonicalFormatting() {
        assertEquals("1234567.89", canon("1234567.89"))
        assertEquals("-4.5", canon("-4.5"))
        assertEquals("0.333333333333", canonE("1÷3"))
        assertEquals("1E12", canon("1e12"))
        assertEquals("-1.5E-12", canon("-1.5e-12"))
        assertEquals("999999999999", canon("999999999999"))
        assertEquals("0.000000001", canon("1e-9"))
    }

    @Test
    fun canonicalRawFormatting() {
        assertEquals("0.3333333333333333333333333333333333", rawE("1÷3"))
        assertEquals("0.3", rawE("0.1+0.2"))
        assertEquals("5", raw("5.0"))
        assertEquals("0", raw("-0.0"))
        assertEquals("1E-9999", raw("1E-9999"))
        assertEquals("1E-9999", rawE("10^−9999"))
        assertEquals("1E200", raw("1E+200"))
        assertEquals("1E1000", rawE("10^1000"))
        assertEquals("0.125", rawE("2^−3"))
        assertEquals("1.414213562373095048801688724209698", rawE("√(2)"))
    }

    @Test
    fun percentGoldenRows() {
        val cases = listOf(
            "50+10%" to "55",
            "200−15%" to "170",
            "100+10%+10%" to "121",
            "200×10%" to "20",
            "200÷10%" to "2000",
            "50%" to "0.5",
            "50%+1" to "1.5",
            "50%+10%" to "0.55",
            "(100+10)%" to "1.1",
            "100+(10+5)%" to "115",
            "100+10%%" to "100.1",
            "50%%" to "0.005",
        )
        for ((expr, expected) in cases) {
            assertEquals("display for $expr", expected, fmtE(expr))
            assertEquals("canonical for $expr", expected, canonE(expr))
        }
    }

    @Test
    fun powersAndHugeScalesNeverThrow() {
        assertEquals("1E1000", rawE("10^1000"))
        assertEquals("0.125", rawE("2^−3"))
        val values = listOf(
            dec("1e+999999"),
            dec("1e-999999"),
            dec("123456789012345678901234567890.123456789"),
            dec("-0.0000000000000000000000000000000000001"),
            dec("999999999999.5"),
            dec("2.5000"),
        )
        for (value in values) {
            assertTrue(NumberFormatter.format(value).isNotEmpty())
            assertTrue(NumberFormatter.canonical(value).isNotEmpty())
            assertTrue(NumberFormatter.canonicalRaw(value).isNotEmpty())
        }
    }
}
