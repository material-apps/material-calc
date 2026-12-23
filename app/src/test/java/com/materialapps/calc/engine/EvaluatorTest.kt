package com.materialapps.calc.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluatorTest {

    private fun eval(
        s: String,
        unit: AngleUnit = AngleUnit.DEG,
        ans: BigDecimal? = null,
    ): EvalResult = when (val parsed = Parser.parse(s)) {
        is ParseResult.Success -> Evaluator.evaluate(parsed.expr, unit, ans)
        is ParseResult.Failure -> EvalResult.Failure(parsed.error)
    }

    private fun success(r: EvalResult): BigDecimal {
        assertTrue("Expected success but got $r", r is EvalResult.Success)
        return (r as EvalResult.Success).value
    }

    /** BigDecimal accepts ASCII `-` only; normalize canonical U+2212 minus in test data. */
    private fun dec(s: String): BigDecimal = BigDecimal(s.replace('−', '-'))

    private fun assertValue(expected: String, r: EvalResult) {
        val actual = success(r)
        assertTrue(
            "Expected $expected but got $actual",
            dec(expected).compareTo(actual) == 0,
        )
    }

    private fun assertClose(expected: String, tolerance: String, r: EvalResult) {
        val actual = success(r)
        val diff = actual.subtract(dec(expected)).abs()
        assertTrue(
            "Expected $expected ± $tolerance but got $actual",
            diff <= dec(tolerance),
        )
    }

    private fun assertRelClose(expected: String, relTolerance: String, r: EvalResult) {
        val exp = dec(expected)
        val actual = success(r)
        val diff = actual.subtract(exp).abs()
        assertTrue(
            "Expected $expected rel $relTolerance but got $actual",
            diff <= exp.abs().multiply(dec(relTolerance)),
        )
    }

    private fun assertError(expected: CalcError, r: EvalResult) {
        assertEquals(EvalResult.Failure(expected), r)
    }

    @Test
    fun basicDecimalArithmetic() {
        assertValue("0.3", eval("0.1+0.2"))
        assertValue("6", eval("2+2×2"))
        assertValue("512", eval("2^3^2"))
        assertValue("−4", eval("−2^2"))
        assertValue("0.3333333333333333333333333333333333", eval("1÷3"))
        assertValue("2.5", eval("10÷4"))
        assertValue("0.001953125", eval("2^−3^2"))
        assertValue("0", eval("−0"))
        // Unicode operator forms in the test source are the canonical ones.
        assertValue("−5", eval("2−7"))
    }

    @Test
    fun percentTableFromSpec() {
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
            assertValue(expected, eval(expr))
        }
    }

    @Test
    fun powers() {
        assertValue("1024", eval("2^10"))
        assertValue("0.125", eval("2^−3"))
        assertValue("−8", eval("(−2)^3"))
        assertClose("1.4142135623730951", "1e-15", eval("2^0.5"))
        assertValue("2", eval("4^0.5"))
        assertValue("1", eval("0^0"))
        assertValue("0", eval("0^5"))
        assertValue("64", eval("2^3!"))
        assertError(CalcError.DIVISION_BY_ZERO, eval("0^−2"))
        assertError(CalcError.DOMAIN, eval("(−2)^0.5"))
    }

    @Test
    fun factorials() {
        assertValue("1", eval("0!"))
        assertValue("120", eval("5!"))
        assertValue("120", eval("5.0!"))
        assertValue("720", eval("3!!"))
        assertError(CalcError.DOMAIN, eval("(−1)!"))
        assertError(CalcError.DOMAIN, eval("2.5!"))
        assertError(CalcError.OVERFLOW, eval("171!"))
        val f170 = success(eval("170!"))
        assertTrue("170! too small: $f170", f170 > BigDecimal("7e306"))
        assertTrue("170! too large: $f170", f170 < BigDecimal("1e307"))
    }

    @Test
    fun roots() {
        assertClose(
            "1.414213562373095048801688724209698",
            "1e-33",
            eval("√(2)"),
        )
        assertValue("0", eval("√(0)"))
        assertValue("2", eval("√(4)"))
        assertValue("−2", eval("∛(−8)"))
        assertValue("3", eval("∛(27)"))
        assertValue("1e200", eval("√(1e400)"))
        assertTrue(success(eval("√(1e-400)")) > BigDecimal.ZERO)
        assertRelClose(
            "9.994998749374609101357260611157897E154",
            "1e-33",
            eval("√(9.99e309)"),
        )
    }

    @Test
    fun extremeIntegerPowers() {
        assertError(CalcError.OVERFLOW, eval("(1e999999)^9999"))
        assertValue("0", eval("(1e-999999)^9999"))
        assertValue("0", eval("(1e999999)^−9999"))
        assertError(CalcError.OVERFLOW, eval("(1e-999999)^−9999"))
        val mild = success(eval("1.001^9999"))
        assertTrue("1.001^9999 too small: $mild", mild > BigDecimal("1e4"))
        assertTrue("1.001^9999 too large: $mild", mild < BigDecimal("1e5"))
        assertError(CalcError.OVERFLOW, eval("2^9999"))
        // Out-of-Double-range bases still within the 1e1000 limit.
        assertValue("1e800", eval("(1e400)^2"))
        assertValue("1e1000", eval("(1e500)^2"))
        assertValue("1e1000", eval("(1e1000)^1"))
        assertValue("1e800", eval("(1e-400)^−2"))
        assertValue("1e648", eval("(1e-324)^−2"))
    }

    @Test
    fun trigAndLogFunctions() {
        assertClose("1", "1e-14", eval("ln(e)"))
        assertValue("0", eval("ln(1)"))
        assertClose("3", "1e-14", eval("log(1000)"))
        assertClose("0.5", "1e-14", eval("sin(30)"))
        assertClose("0.5", "1e-14", eval("cos(60)"))
        assertClose("1", "1e-14", eval("tan(45)"))
        assertClose("1", "1e-14", eval("cos(0)"))
        assertClose("1", "1e-14", eval("sin(π÷2)", AngleUnit.RAD))
        assertClose("90", "1e-12", eval("asin(1)"))
        assertClose("90", "1e-12", eval("acos(0)"))
        assertClose("45", "1e-12", eval("atan(1)"))
        assertClose("1.5707963267948966", "1e-15", eval("asin(1)", AngleUnit.RAD))
    }

    @Test
    fun domainErrors() {
        assertError(CalcError.DOMAIN, eval("asin(2)"))
        assertError(CalcError.DOMAIN, eval("acos(−2)"))
        assertError(CalcError.DOMAIN, eval("ln(0)"))
        assertError(CalcError.DOMAIN, eval("log(−1)"))
        assertError(CalcError.DOMAIN, eval("√(−1)"))
        assertError(CalcError.DOMAIN, eval("tan(90)"))
        assertError(CalcError.DOMAIN, eval("tan(270)"))
        assertError(CalcError.DOMAIN, eval("tan(−90)"))
        assertError(CalcError.DOMAIN, eval("tan(450)"))
        assertTrue(eval("tan(90.0001)") is EvalResult.Success)
    }

    @Test
    fun ansHandling() {
        assertError(CalcError.INCOMPLETE, eval("ANS"))
        assertValue("42", eval("ANS+1", ans = BigDecimal("41")))
        assertValue("3", eval("2×ANS", ans = BigDecimal("1.5")))
        assertValue("0", eval("ANS", ans = BigDecimal.ZERO))
    }

    @Test
    fun overflowAndLimits() {
        assertValue("1e1000", eval("10^1000"))
        assertError(CalcError.OVERFLOW, eval("10^1001"))
        assertError(CalcError.OVERFLOW, eval("(1e400)^3"))
        assertError(CalcError.OVERFLOW, eval("1e400×1e700"))
        assertValue("1e400", eval("1e400"))
        assertError(CalcError.OVERFLOW, eval("1e1001"))
        assertTrue(success(eval("10^−9999")) > BigDecimal.ZERO)
    }

    @Test
    fun divisionByZero() {
        assertError(CalcError.DIVISION_BY_ZERO, eval("1÷0"))
        assertError(CalcError.DIVISION_BY_ZERO, eval("1÷(2−2)"))
        assertError(CalcError.DIVISION_BY_ZERO, eval("1÷0%"))
    }

    @Test
    fun strictEvaluationOrder() {
        assertError(CalcError.DIVISION_BY_ZERO, eval("1÷0+ANS"))
        assertError(CalcError.INCOMPLETE, eval("ANS+1÷0"))
        assertError(CalcError.DOMAIN, eval("ln(−1)+1"))
        assertError(CalcError.DOMAIN, eval("√(−1)×0"))
    }

    @Test
    fun evaluatorNeverThrowsForParseableInputs() {
        val expressions = listOf(
            "1+2",
            "√(1e400)",
            "√(1e-400)",
            "sin(123456789012345678901234567890)",
            "2^999999999",
            "2^−9999",
            "50%!",
            "0!",
            "1÷0",
            "ln(1)",
            "tan(90.0001)",
            "3!%",
            "−50%",
            "100+10%%",
            "2^sin(3)",
            "5.",
            ".5",
            "−0",
        )
        for (expr in expressions) {
            val parsed = Parser.parse(expr)
            assertTrue("Expected parse success for <$expr>: $parsed", parsed is ParseResult.Success)
            val exprAst = (parsed as ParseResult.Success).expr
            val result = Evaluator.evaluate(exprAst)
            assertTrue(result is EvalResult.Success || result is EvalResult.Failure)
        }
    }

    @Test
    fun deepParenthesesEvaluate() {
        val nested = "(".repeat(50) + "1+2" + ")".repeat(50)
        assertValue("3", eval(nested))
    }
}
