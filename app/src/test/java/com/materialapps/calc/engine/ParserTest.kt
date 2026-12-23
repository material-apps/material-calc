package com.materialapps.calc.engine

import java.math.BigDecimal
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {

    private fun num(s: String) = Number(BigDecimal(s))

    private fun parseOk(input: String): Expr {
        val result = Parser.parse(input)
        if (result !is ParseResult.Success) {
            throw AssertionError("Expected success for <$input> but got $result")
        }
        return result.expr
    }

    private fun assertParses(input: String, expected: Expr) {
        assertEquals("parse <$input>", expected, parseOk(input))
    }

    private fun assertError(input: String, expected: CalcError) {
        assertEquals("parse <$input>", ParseResult.Failure(expected), Parser.parse(input))
    }

    @Test
    fun precedenceOfAddSubtractMultiplyDivide() {
        assertParses(
            "1+2×3",
            Binary(BinOp.ADD, num("1"), Binary(BinOp.MUL, num("2"), num("3"))),
        )
        assertParses(
            "1×2+3",
            Binary(BinOp.ADD, Binary(BinOp.MUL, num("1"), num("2")), num("3")),
        )
        assertParses(
            "2×3−4÷2",
            Binary(
                BinOp.SUB,
                Binary(BinOp.MUL, num("2"), num("3")),
                Binary(BinOp.DIV, num("4"), num("2")),
            ),
        )
        assertParses(
            "2+3×4^2",
            Binary(
                BinOp.ADD,
                num("2"),
                Binary(BinOp.MUL, num("3"), Binary(BinOp.POW, num("4"), num("2"))),
            ),
        )
        assertParses(
            "(1+2)×3",
            Binary(BinOp.MUL, Binary(BinOp.ADD, num("1"), num("2")), num("3")),
        )
    }

    @Test
    fun addSubtractMultiplyDivideAreLeftAssociative() {
        assertParses(
            "1−2−3",
            Binary(BinOp.SUB, Binary(BinOp.SUB, num("1"), num("2")), num("3")),
        )
        assertParses(
            "8÷4÷2",
            Binary(BinOp.DIV, Binary(BinOp.DIV, num("8"), num("4")), num("2")),
        )
        assertParses(
            "6÷2×3",
            Binary(BinOp.MUL, Binary(BinOp.DIV, num("6"), num("2")), num("3")),
        )
    }

    @Test
    fun powerIsRightAssociativeAndBindsTighterThanUnaryMinus() {
        assertParses(
            "2^3^2",
            Binary(BinOp.POW, num("2"), Binary(BinOp.POW, num("3"), num("2"))),
        )
        assertParses("−2^2", UnaryMinus(Binary(BinOp.POW, num("2"), num("2"))))
        assertParses("(−2)^2", Binary(BinOp.POW, UnaryMinus(num("2")), num("2")))
        assertParses("2^3!", Binary(BinOp.POW, num("2"), Factorial(num("3"))))
        assertParses("−5!", UnaryMinus(Factorial(num("5"))))
        assertParses("2^−3", Binary(BinOp.POW, num("2"), UnaryMinus(num("3"))))
        assertParses(
            "2^−3^2",
            Binary(BinOp.POW, num("2"), UnaryMinus(Binary(BinOp.POW, num("3"), num("2")))),
        )
        assertParses("2^+3", Binary(BinOp.POW, num("2"), num("3")))
        assertParses(
            "2^sin(3)",
            Binary(BinOp.POW, num("2"), FunctionCall(Fn.SIN, num("3"))),
        )
    }

    @Test
    fun unaryMinusAndPlusForms() {
        assertParses("−−2", UnaryMinus(UnaryMinus(num("2"))))
        assertParses("−(−2)", UnaryMinus(UnaryMinus(num("2"))))
        assertParses("+5", num("5"))
        assertParses("−2", UnaryMinus(num("2")))
        assertParses("−+2", UnaryMinus(num("2")))
        assertParses(
            "2×−3",
            Binary(BinOp.MUL, num("2"), UnaryMinus(num("3"))),
        )
        assertParses(
            "2+−3",
            Binary(BinOp.ADD, num("2"), UnaryMinus(num("3"))),
        )
    }

    @Test
    fun percentAndFactorialChains() {
        assertParses("50%%", Percent(Percent(num("50"))))
        assertParses("3!!", Factorial(Factorial(num("3"))))
        assertParses("50%!", Factorial(Percent(num("50"))))
        assertParses("3!%", Percent(Factorial(num("3"))))
        assertParses("−50%", UnaryMinus(Percent(num("50"))))
        assertParses(
            "100+10%",
            Binary(BinOp.ADD, num("100"), Percent(num("10"))),
        )
        assertParses(
            "(100+10)%",
            Percent(Binary(BinOp.ADD, num("100"), num("10"))),
        )
        assertParses(
            "100+10%%",
            Binary(BinOp.ADD, num("100"), Percent(Percent(num("10")))),
        )
        assertParses(
            "100+(10+5)%",
            Binary(
                BinOp.ADD,
                num("100"),
                Percent(Binary(BinOp.ADD, num("10"), num("5"))),
            ),
        )
        assertParses(
            "2^3!",
            Binary(BinOp.POW, num("2"), Factorial(num("3"))),
        )
    }

    @Test
    fun implicitMultiplicationForms() {
        val pi = Const(ConstKind.PI)
        assertParses(
            "2(3+4)",
            Binary(BinOp.MUL, num("2"), Binary(BinOp.ADD, num("3"), num("4"))),
        )
        assertParses("2π", Binary(BinOp.MUL, num("2"), pi))
        assertParses("π2", Binary(BinOp.MUL, pi, num("2")))
        assertParses(
            "(1+2)(3+4)",
            Binary(
                BinOp.MUL,
                Binary(BinOp.ADD, num("1"), num("2")),
                Binary(BinOp.ADD, num("3"), num("4")),
            ),
        )
        assertParses("2√(9)", Binary(BinOp.MUL, num("2"), FunctionCall(Fn.SQRT, num("9"))))
        assertParses("2∛(8)", Binary(BinOp.MUL, num("2"), FunctionCall(Fn.CBRT, num("8"))))
        assertParses("2e", Binary(BinOp.MUL, num("2"), Const(ConstKind.E)))
        assertParses(
            "esin(1)",
            Binary(BinOp.MUL, Const(ConstKind.E), FunctionCall(Fn.SIN, num("1"))),
        )
        assertParses(
            "2sin(30)",
            Binary(BinOp.MUL, num("2"), FunctionCall(Fn.SIN, num("30"))),
        )
        assertParses("3!2", Binary(BinOp.MUL, Factorial(num("3")), num("2")))
        assertParses("50%(2)", Binary(BinOp.MUL, Percent(num("50")), num("2")))
        assertParses("2 3", Binary(BinOp.MUL, num("2"), num("3")))
        assertParses(
            "2π^2",
            Binary(BinOp.MUL, num("2"), Binary(BinOp.POW, pi, num("2"))),
        )
        assertParses(
            "2^3(4)",
            Binary(BinOp.MUL, Binary(BinOp.POW, num("2"), num("3")), num("4")),
        )
        assertParses(
            "2(3)(4)",
            Binary(
                BinOp.MUL,
                Binary(BinOp.MUL, num("2"), num("3")),
                num("4"),
            ),
        )
        assertParses(
            "sin(1)sin(2)",
            Binary(
                BinOp.MUL,
                FunctionCall(Fn.SIN, num("1")),
                FunctionCall(Fn.SIN, num("2")),
            ),
        )
    }

    @Test
    fun implicitMultiplicationHasMultiplyDividePrecedence() {
        val pi = Const(ConstKind.PI)
        assertParses(
            "1÷2π",
            Binary(BinOp.MUL, Binary(BinOp.DIV, num("1"), num("2")), pi),
        )
        assertParses(
            "6÷2(1+2)",
            Binary(
                BinOp.MUL,
                Binary(BinOp.DIV, num("6"), num("2")),
                Binary(BinOp.ADD, num("1"), num("2")),
            ),
        )
        assertParses(
            "−2(3+4)",
            Binary(
                BinOp.MUL,
                UnaryMinus(num("2")),
                Binary(BinOp.ADD, num("3"), num("4")),
            ),
        )
        assertParses(
            "2×3(4)",
            Binary(BinOp.MUL, Binary(BinOp.MUL, num("2"), num("3")), num("4")),
        )
        assertParses(
            "2(3)×4",
            Binary(BinOp.MUL, Binary(BinOp.MUL, num("2"), num("3")), num("4")),
        )
        assertParses(
            "1+2(3)",
            Binary(BinOp.ADD, num("1"), Binary(BinOp.MUL, num("2"), num("3"))),
        )
    }

    @Test
    fun constantsAndFunctions() {
        assertParses("π", Const(ConstKind.PI))
        assertParses("e", Const(ConstKind.E))
        assertParses("ANS", Const(ConstKind.ANS))
        assertParses("ANS+1", Binary(BinOp.ADD, Const(ConstKind.ANS), num("1")))
        assertParses("π×2", Binary(BinOp.MUL, Const(ConstKind.PI), num("2")))
        assertParses("sin(0)", FunctionCall(Fn.SIN, num("0")))
        assertParses("cos(0)", FunctionCall(Fn.COS, num("0")))
        assertParses("tan(45)", FunctionCall(Fn.TAN, num("45")))
        assertParses("asin(0.5)", FunctionCall(Fn.ASIN, num("0.5")))
        assertParses("acos(0.5)", FunctionCall(Fn.ACOS, num("0.5")))
        assertParses("atan(1)", FunctionCall(Fn.ATAN, num("1")))
        assertParses("ln(1)", FunctionCall(Fn.LN, num("1")))
        assertParses("log(100)", FunctionCall(Fn.LOG, num("100")))
        assertParses("√(9)", FunctionCall(Fn.SQRT, num("9")))
        assertParses("∛(8)", FunctionCall(Fn.CBRT, num("8")))
        assertParses(
            "sin(cos(0))",
            FunctionCall(Fn.SIN, FunctionCall(Fn.COS, num("0"))),
        )
        assertParses(
            "sin(30)+cos(60)×2",
            Binary(
                BinOp.ADD,
                FunctionCall(Fn.SIN, num("30")),
                Binary(BinOp.MUL, FunctionCall(Fn.COS, num("60")), num("2")),
            ),
        )
        assertParses("sin ( 30 )", FunctionCall(Fn.SIN, num("30")))
        assertParses(
            "√(9+16)",
            FunctionCall(Fn.SQRT, Binary(BinOp.ADD, num("9"), num("16"))),
        )
    }

    @Test
    fun numberLiteralsAndExponentTokens() {
        assertParses("5.", num("5"))
        assertParses(".5", num("0.5"))
        assertParses("0", num("0"))
        assertParses("123.450", num("123.450"))
        assertParses("1.5E-12", num("1.5E-12"))
        assertParses("1.5e-12", num("1.5E-12"))
        assertParses("1.5E+12", num("1.5E+12"))
        assertParses("2e3", num("2000"))
        assertParses("2E3", num("2000"))
        assertParses("2e+3", num("2000"))
        assertParses("5.e2", num("500"))
        assertParses(".5e2", num("50"))
        assertParses("1.5e", Binary(BinOp.MUL, num("1.5"), Const(ConstKind.E)))
        assertParses("2e", Binary(BinOp.MUL, num("2"), Const(ConstKind.E)))
    }

    @Test
    fun numberNodesCompareByNumericValue() {
        assertEquals(num("2000"), num("2e3"))
        assertEquals(num("2e3"), num("2000"))
        assertEquals(num("2e3").hashCode(), num("2000").hashCode())
        assertEquals(num("5"), num("5.0"))
        assertEquals(num("0"), num("0.000"))
        assertEquals(num("5").hashCode(), num("5.00").hashCode())
        assertNotEquals(num("1"), num("2"))
        assertNotEquals(
            Binary(BinOp.ADD, num("1"), num("2")),
            Binary(BinOp.SUB, num("1"), num("2")),
        )
    }

    @Test
    fun constructedAstEqualsParsedAst() {
        val expected = Binary(
            BinOp.ADD,
            Percent(num("50")),
            Binary(BinOp.MUL, num("2"), FunctionCall(Fn.SQRT, num("9"))),
        )
        assertEquals(expected, parseOk("50%+2√(9)"))

        val mixed = Binary(
            BinOp.DIV,
            Binary(
                BinOp.ADD,
                Number(BigDecimal("1.50")),
                Percent(Const(ConstKind.PI)),
            ),
            UnaryMinus(FunctionCall(Fn.LOG, Factorial(Number(BigDecimal("3.0"))))),
        )
        assertEquals(mixed, parseOk("(1.5+π%)÷−log(3!)"))
    }

    @Test
    fun incompleteInputs() {
        val inputs = listOf(
            "",
            "   ",
            "\t\n",
            "2+",
            "2−",
            "2×",
            "2÷",
            "2^",
            "2+3−",
            "2×3+",
            "−",
            "+",
            "−+",
            "−−",
            "2^−",
            "sin",
            "sin(",
            "sin(2",
            "sin(2+",
            "√",
            "√(",
            "∛(",
            "(",
            "2×(",
            "((2)",
            "(2+3",
            "(2+",
            "50%+",
            "3!×",
        )
        for (input in inputs) assertError(input, CalcError.INCOMPLETE)
    }

    @Test
    fun syntaxErrors() {
        val inputs = listOf(
            ")",
            "2)",
            "(2))",
            "2+3)",
            ")(2",
            "%",
            "!",
            "%2",
            "!3",
            "2+%3",
            "2+!3",
            "2×÷3",
            "2+×3",
            "2××3",
            "2^^3",
            "2÷÷3",
            "×2",
            "÷2",
            "^2",
            "sin 30",
            "sin30",
            "sin+1",
            "sin)",
            "√9",
            "√)",
            "2√9",
            "sin()",
            "()",
            "2()",
            "sin(30))",
            "2*3",
            "2/3",
            "2-3",
            "2−*3",
            "@",
            "2@3",
            "abc",
            "ans(1)",
            "x",
            "E",
            "2E",
            "1E−12",
            ".",
            "2#3",
            "π?",
            "2²",
            "sinh(1)",
            "cot(1)",
            "sqrt(9)",
            "Ans",
        )
        for (input in inputs) assertError(input, CalcError.SYNTAX)
    }

    @Test
    fun pathologicalDepthFailsWithoutThrowing() {
        assertError("(".repeat(1000), CalcError.SYNTAX)
        assertError("(".repeat(1000) + "1" + ")".repeat(1000), CalcError.SYNTAX)
        assertError("−".repeat(1000) + "2", CalcError.SYNTAX)
        assertError("2^".repeat(1000) + "2", CalcError.SYNTAX)
        // Ordinary nesting below the guard is unaffected.
        assertParses("(".repeat(20) + "1" + ")".repeat(20), num("1"))
    }

    @Test
    fun randomGarbageNeverThrows() {
        val alphabet =
            "0123456789.eE+-−×÷^()%!π√∛sincoatlgbANSx @#*/,".toCharArray()
        val random = Random(20261223)
        repeat(500) {
            val length = random.nextInt(0, 24)
            val input = buildString(length) {
                repeat(length) { append(alphabet[random.nextInt(alphabet.size)]) }
            }
            val result = Parser.parse(input)
            if (result is ParseResult.Failure) {
                assertTrue(
                    "Unexpected error $result for <$input>",
                    result.error == CalcError.INCOMPLETE || result.error == CalcError.SYNTAX,
                )
            }
        }
    }
}
