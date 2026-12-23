package com.materialapps.calc.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class LexerTest {

    private fun ok(input: String): List<Token> {
        val result = Lexer.tokenize(input)
        if (result !is LexResult.Success) {
            throw AssertionError("Expected tokens for <$input> but got $result")
        }
        return result.tokens
    }

    private fun fails(input: String) {
        assertEquals("lex <$input>", LexResult.Failure(CalcError.SYNTAX), Lexer.tokenize(input))
    }

    @Test
    fun emptyAndWhitespaceOnlyInputsYieldNoTokens() {
        assertEquals(LexResult.Success(emptyList<Token>()), Lexer.tokenize(""))
        assertEquals(LexResult.Success(emptyList<Token>()), Lexer.tokenize(" \t\n\r"))
    }

    @Test
    fun canonicalOperatorCharactersMapToTokens() {
        assertEquals(
            listOf(
                Token.Plus,
                Token.Minus,
                Token.Times,
                Token.Divide,
                Token.Power,
                Token.LParen,
                Token.RParen,
                Token.Percent,
                Token.Factorial,
            ),
            ok("+−×÷^()%!"),
        )
    }

    @Test
    fun whitespaceIsIgnoredBetweenTokens() {
        assertEquals(
            listOf(Token.Num(BigDecimal("2")), Token.Plus, Token.Num(BigDecimal("3"))),
            ok(" 2 \t+ \n 3 "),
        )
    }

    @Test
    fun numberLiteralsAreNormalizedForBigDecimal() {
        assertEquals(listOf(Token.Num(BigDecimal("5"))), ok("5."))
        assertEquals(listOf(Token.Num(BigDecimal("0.5"))), ok(".5"))
        assertEquals(listOf(Token.Num(BigDecimal("5"))), ok("5"))
        assertEquals(listOf(Token.Num(BigDecimal("1.5E-12"))), ok("1.5E-12"))
        assertEquals(listOf(Token.Num(BigDecimal("2e3"))), ok("2e3"))
        assertEquals(listOf(Token.Num(BigDecimal("5e2"))), ok("5.e2"))
        assertEquals(listOf(Token.Num(BigDecimal("0.5e2"))), ok(".5e2"))
    }

    @Test
    fun exponentIsOnlyConsumedWhenFollowedByDigits() {
        // No digits after e: the number ends and `e` is Euler's constant.
        assertEquals(
            listOf(Token.Num(BigDecimal("2")), Token.Const(ConstKind.E)),
            ok("2e"),
        )
        assertEquals(
            listOf(
                Token.Num(BigDecimal("2")),
                Token.Const(ConstKind.E),
                Token.Plus,
            ),
            ok("2e+"),
        )
        assertEquals(listOf(Token.Num(BigDecimal("2e+3"))), ok("2e+3"))
        assertEquals(listOf(Token.Num(BigDecimal("2E3"))), ok("2E3"))
    }

    @Test
    fun constantsAndFunctionNamesAreMatchedGreedilyWithoutFullWordCommitment() {
        assertEquals(
            listOf(
                Token.Const(ConstKind.E),
                Token.Function(Fn.SIN),
                Token.LParen,
                Token.Num(BigDecimal("1")),
                Token.RParen,
            ),
            ok("esin(1)"),
        )
        assertEquals(
            listOf(
                Token.Function(Fn.SIN),
                Token.Num(BigDecimal("30")),
            ),
            ok("sin30"),
        )
        assertEquals(
            listOf(
                Token.Const(ConstKind.ANS),
                Token.Plus,
                Token.Const(ConstKind.PI),
                Token.Times,
                Token.Const(ConstKind.E),
            ),
            ok("ANS+π×e"),
        )
    }

    @Test
    fun allFunctionsAndRootsAreRecognized() {
        val names = listOf(
            "sin" to Fn.SIN,
            "cos" to Fn.COS,
            "tan" to Fn.TAN,
            "asin" to Fn.ASIN,
            "acos" to Fn.ACOS,
            "atan" to Fn.ATAN,
            "ln" to Fn.LN,
            "log" to Fn.LOG,
            "√" to Fn.SQRT,
            "∛" to Fn.CBRT,
        )
        for ((name, fn) in names) {
            assertEquals(listOf(Token.Function(fn)), ok(name))
        }
    }

    @Test
    fun invalidCharactersAndWordsFailWithSyntax() {
        val inputs = listOf(
            "@",
            "*",
            "/",
            "-",
            ".",
            "E",
            "ans",
            "x",
            "2*3",
            "2/3",
            "2-3",
            "sinh",
            "cot",
            "sqrt",
            "#",
            ",",
            "2E+",
        )
        for (input in inputs) fails(input)
    }

    @Test
    fun outOfRangeExponentFailsWithoutThrowing() {
        fails("1e999999999")
        fails("1e-999999999")
        fails("1e99999999999999999999")
        fails("1e-99999999999999999999")
    }

    @Test
    fun exponentBoundaryValuesStayValid() {
        assertEquals(listOf(Token.Num(BigDecimal("1e999999"))), ok("1e999999"))
        assertEquals(listOf(Token.Num(BigDecimal("1e-999999"))), ok("1e-999999"))
        assertEquals(listOf(Token.Num(BigDecimal("1e1001"))), ok("1e1001"))
    }
}
