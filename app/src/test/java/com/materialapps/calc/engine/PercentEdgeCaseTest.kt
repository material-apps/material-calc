package com.materialapps.calc.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Percent-semantics edge cases beyond the spec §3 golden table.
 *
 * Each expected value is derived from the three §3 rules: additive percent for
 * a direct Percent right operand of `+`/`−`, multiplicative percent for
 * `×`/`÷`, and plain B/100 in every other position (including nesting and
 * parenthesized additive expressions).
 */
class PercentEdgeCaseTest {

    private fun evaluate(input: String): EvalResult {
        val parsed = Parser.parse(input)
        assertTrue("parse <$input>: $parsed", parsed is ParseResult.Success)
        return Evaluator.evaluate((parsed as ParseResult.Success).expr, AngleUnit.DEG)
    }

    private fun successValue(input: String): BigDecimal {
        val result = evaluate(input)
        assertTrue("eval <$input>: $result", result is EvalResult.Success)
        return (result as EvalResult.Success).value
    }

    @Test
    fun percentCombinationsMatchSpecRules() {
        val cases = listOf(
            Triple("100−25%", "75", "75"),
            Triple("0+10%", "0", "0"),
            Triple("50%×2", "1", "1"),
            Triple("2×50%", "1", "1"),
            Triple("100÷50%", "200", "200"),
            Triple("100+(50%×2)", "101", "101"),
            Triple("−50%", "−0.5", "-0.5"),
            Triple("100+50%%", "100.5", "100.5"),
            Triple("100×10%%", "0.1", "0.1"),
            Triple("(100+10)%", "1.1", "1.1"),
            Triple("100−50%%", "99.5", "99.5"),
            Triple("100÷10%%", "100,000", "100000"),
            Triple("100+(50%)", "150", "150"),
            Triple("100+50%×2", "101", "101"),
            Triple("−50%+10%", "−0.55", "-0.55"),
            Triple("200%÷50%", "4", "4"),
        )
        for ((expression, expectedDisplay, expectedCanonical) in cases) {
            val value = successValue(expression)
            assertTrue(
                "numeric value for $expression",
                value.compareTo(BigDecimal(expectedCanonical)) == 0,
            )
            assertEquals(
                "display for $expression",
                expectedDisplay,
                NumberFormatter.format(value),
            )
            assertEquals(
                "canonical for $expression",
                expectedCanonical,
                NumberFormatter.canonical(value),
            )
        }
    }

    @Test
    fun emptyPercentParenthesesIsSyntaxError() {
        assertEquals(ParseResult.Failure(CalcError.SYNTAX), Parser.parse("100+()%"))
        assertEquals(ParseResult.Failure(CalcError.SYNTAX), Parser.parse("()%"))
    }
}
