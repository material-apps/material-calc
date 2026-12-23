package com.materialapps.calc.engine

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputControllerTest {

    private fun edit(expression: String): InputState =
        InputState(expression = expression, mode = InputMode.EDITING)

    private fun result(expression: String, pre: String? = null): InputState =
        InputState(expression = expression, mode = InputMode.RESULT, preEqualsExpression = pre)

    private fun apply(
        state: InputState,
        action: InputAction,
        hasAns: Boolean = true,
    ): InputState = InputController.apply(state, action, hasAns)

    private fun chain(start: InputState, vararg actions: InputAction): InputState =
        actions.fold(start) { state, action -> apply(state, action) }

    private fun editChain(vararg actions: InputAction): InputState =
        chain(InputState(), *actions)

    private fun exprAfter(vararg actions: InputAction): String =
        editChain(*actions).expression

    private fun evaluate(expression: String, ans: BigDecimal? = null): String {
        val parsed = Parser.parse(expression)
        assertTrue("parse failed for <$expression>: $parsed", parsed is ParseResult.Success)
        val expr = (parsed as ParseResult.Success).expr
        val evaluated = Evaluator.evaluate(expr, AngleUnit.DEG, ans)
        assertTrue("eval failed for <$expression>: $evaluated", evaluated is EvalResult.Success)
        val value = (evaluated as EvalResult.Success).value
        return NumberFormatter.canonical(value)
    }

    @Test
    fun stateDefaults() {
        val state = InputState()
        assertEquals("", state.expression)
        assertEquals(InputMode.EDITING, state.mode)
        assertNull(state.preEqualsExpression)
    }

    @Test
    fun digitRules() {
        assertEquals("0", exprAfter(InputAction.Digit(0)))
        assertEquals("5", exprAfter(InputAction.Digit(0), InputAction.Digit(5)))
        assertEquals("0", exprAfter(InputAction.Digit(0), InputAction.Digit(0)))
        assertEquals("12", exprAfter(InputAction.Digit(1), InputAction.Digit(2)))
        assertEquals("105", chain(edit("10"), InputAction.Digit(5)).expression)
        assertEquals("2+3", chain(edit("2+"), InputAction.Digit(3)).expression)
        assertEquals("(5", chain(edit("("), InputAction.Digit(5)).expression)
        assertEquals("−5", chain(edit("−"), InputAction.Digit(5)).expression)
        assertEquals("π2", chain(edit("π"), InputAction.Digit(2)).expression)
        assertEquals("ANS3", chain(edit("ANS"), InputAction.Digit(3)).expression)
        assertEquals("5%3", chain(edit("5%"), InputAction.Digit(3)).expression)
        // A trailing zero literal alone is replaced by the new digit.
        assertEquals("2+5", chain(edit("2+0"), InputAction.Digit(5)).expression)
        assertEquals("5", chain(edit("0"), InputAction.Digit(5)).expression)
    }

    @Test
    fun digitAfterSquareTokenMergesIntoExponent() {
        val squared = chain(edit("5"), InputAction.Square)
        assertEquals("5^2", squared.expression)
        assertEquals("5^23", chain(squared, InputAction.Digit(3)).expression)
        assertEquals(
            "5^234",
            chain(squared, InputAction.Digit(3), InputAction.Digit(4)).expression,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun digitRejectsOutOfRange() {
        InputAction.Digit(10)
    }

    @Test
    fun decimalRules() {
        assertEquals("0.", exprAfter(InputAction.Decimal))
        assertEquals("5.", chain(edit("5"), InputAction.Decimal).expression)
        assertEquals("5.", chain(edit("5."), InputAction.Decimal).expression)
        assertEquals("5.2", chain(edit("5.2"), InputAction.Decimal).expression)
        assertEquals("5E3", chain(edit("5E3"), InputAction.Decimal).expression)
        assertEquals("1.5E-12", chain(edit("1.5E-12"), InputAction.Decimal).expression)
        assertEquals("π×0.", chain(edit("π"), InputAction.Decimal).expression)
        assertEquals("(2)×0.", chain(edit("(2)"), InputAction.Decimal).expression)
        assertEquals("5%×0.", chain(edit("5%"), InputAction.Decimal).expression)
        assertEquals("ANS×0.", chain(edit("ANS"), InputAction.Decimal).expression)
        assertEquals("5^2×0.", chain(edit("5^2"), InputAction.Decimal).expression)
        assertEquals("2+0.", chain(edit("2+"), InputAction.Decimal).expression)
        assertEquals("(0.", chain(edit("("), InputAction.Decimal).expression)
        assertEquals("−0.", chain(edit("−"), InputAction.Decimal).expression)
    }

    @Test
    fun addMultiplyDividePowerRules() {
        val operators = listOf(
            InputAction.Add,
            InputAction.Multiply,
            InputAction.Divide,
            InputAction.Power,
        )
        for (op in operators) {
            assertEquals("", apply(InputState(), op).expression)
            assertEquals("(", apply(edit("("), op).expression)
        }
        assertEquals("2+", chain(edit("2"), InputAction.Add).expression)
        assertEquals("2×", chain(edit("2"), InputAction.Multiply).expression)
        assertEquals("2÷", chain(edit("2"), InputAction.Divide).expression)
        assertEquals("2^", chain(edit("2"), InputAction.Power).expression)
        // A trailing operator run is replaced entirely.
        assertEquals("2+", chain(edit("2+"), InputAction.Add).expression)
        assertEquals("2×", chain(edit("2+"), InputAction.Multiply).expression)
        assertEquals("2÷", chain(edit("2×"), InputAction.Divide).expression)
        assertEquals("2^", chain(edit("2÷+"), InputAction.Power).expression)
        assertEquals("2×3", chain(edit("2"), InputAction.Multiply, InputAction.Digit(3)).expression)
    }

    @Test
    fun subtractRules() {
        assertEquals("−", apply(InputState(), InputAction.Subtract).expression)
        assertEquals("(−", chain(edit("("), InputAction.Subtract).expression)
        assertEquals(
            "(−",
            chain(edit("("), InputAction.Subtract, InputAction.Subtract).expression,
        )
        assertEquals("2−", chain(edit("2"), InputAction.Subtract).expression)
        assertEquals("2−", chain(edit("2+"), InputAction.Subtract).expression)
        assertEquals("2×−", chain(edit("2×"), InputAction.Subtract).expression)
        assertEquals("2÷−", chain(edit("2÷"), InputAction.Subtract).expression)
        assertEquals("2^−", chain(edit("2^"), InputAction.Subtract).expression)
        assertEquals(
            "10^−3",
            exprAfter(
                InputAction.Digit(1),
                InputAction.Digit(0),
                InputAction.Power,
                InputAction.Subtract,
                InputAction.Digit(3),
            ),
        )
        assertEquals(
            "2−",
            exprAfter(InputAction.Digit(2), InputAction.Add, InputAction.Subtract),
        )
        assertEquals(
            "2×−3",
            exprAfter(
                InputAction.Digit(2),
                InputAction.Multiply,
                InputAction.Subtract,
                InputAction.Digit(3),
            ),
        )
        assertEquals("2×−3", chain(edit("2×−"), InputAction.Digit(3)).expression)
        // Operators replace the whole run after a unary minus.
        assertEquals("2+", chain(edit("2×−"), InputAction.Add).expression)
        assertEquals("2×", chain(edit("2×−"), InputAction.Multiply).expression)
        assertEquals("2−", chain(edit("2×−"), InputAction.Subtract).expression)
        assertEquals("2^", chain(edit("2×−"), InputAction.Power).expression)
        assertEquals("2−", chain(edit("2^−"), InputAction.Subtract).expression)
    }

    @Test
    fun percentFactorialSquareRules() {
        val postfixes = listOf(InputAction.Percent, InputAction.Factorial, InputAction.Square)
        for (action in postfixes) {
            assertEquals("", apply(InputState(), action).expression)
            assertEquals("(", apply(edit("("), action).expression)
            assertEquals("2+", apply(edit("2+"), action).expression)
            assertEquals("−", apply(edit("−"), action).expression)
        }
        assertEquals("2%", chain(edit("2"), InputAction.Percent).expression)
        assertEquals(
            "50%%",
            chain(edit("50"), InputAction.Percent, InputAction.Percent).expression,
        )
        assertEquals("5!", chain(edit("5"), InputAction.Factorial).expression)
        assertEquals(
            "5!!",
            chain(edit("5"), InputAction.Factorial, InputAction.Factorial).expression,
        )
        assertEquals("5^2", chain(edit("5"), InputAction.Square).expression)
        assertEquals(
            "5^2^2",
            chain(edit("5"), InputAction.Square, InputAction.Square).expression,
        )
        assertEquals("(2)^2", chain(edit("(2)"), InputAction.Square).expression)
    }

    @Test
    fun parenRules() {
        assertEquals("(", apply(InputState(), InputAction.LeftParen).expression)
        assertEquals("2(", chain(edit("2"), InputAction.LeftParen).expression)
        assertEquals("", apply(InputState(), InputAction.RightParen).expression)
        assertEquals("(", apply(edit("("), InputAction.RightParen).expression)
        assertEquals("2+", apply(edit("2+"), InputAction.RightParen).expression)
        assertEquals(
            "(2)",
            exprAfter(InputAction.LeftParen, InputAction.Digit(2), InputAction.RightParen),
        )
        assertEquals(
            "((2))",
            exprAfter(
                InputAction.LeftParen,
                InputAction.LeftParen,
                InputAction.Digit(2),
                InputAction.RightParen,
                InputAction.RightParen,
            ),
        )
        assertEquals(
            "((2))",
            exprAfter(
                InputAction.LeftParen,
                InputAction.LeftParen,
                InputAction.Digit(2),
                InputAction.RightParen,
                InputAction.RightParen,
                InputAction.RightParen,
            ),
        )
    }

    @Test
    fun reciprocalRules() {
        assertEquals("1÷(", apply(InputState(), InputAction.Reciprocal).expression)
        assertEquals("1÷(2+3)", chain(edit("2+3"), InputAction.Reciprocal).expression)
        assertEquals("1÷(2+(3))", chain(edit("2+(3"), InputAction.Reciprocal).expression)
        assertEquals("1÷(sin(30))", chain(edit("sin(30"), InputAction.Reciprocal).expression)
        assertEquals("1÷((2))", chain(edit("(2"), InputAction.Reciprocal).expression)
        val fromResult = apply(result("5", pre = "2+3"), InputAction.Reciprocal)
        assertEquals(InputState("1÷(5)"), fromResult)
        assertEquals(InputMode.EDITING, fromResult.mode)
        assertNull(fromResult.preEqualsExpression)
        assertEquals(
            InputState("1÷((−5))"),
            apply(result("(−5)", pre = "2−7"), InputAction.Reciprocal),
        )
    }

    @Test
    fun functionAndRootTokens() {
        val cases = listOf(
            Fn.SIN to "sin(",
            Fn.COS to "cos(",
            Fn.TAN to "tan(",
            Fn.ASIN to "asin(",
            Fn.ACOS to "acos(",
            Fn.ATAN to "atan(",
            Fn.LN to "ln(",
            Fn.LOG to "log(",
            Fn.SQRT to "√(",
            Fn.CBRT to "∛(",
        )
        for ((fn, token) in cases) {
            val state = apply(InputState(), InputAction.Fn(fn))
            assertEquals(token, state.expression)
            assertEquals(InputMode.EDITING, state.mode)
        }
        assertEquals("2√(", chain(edit("2"), InputAction.Fn(Fn.SQRT)).expression)
        assertEquals("2+asin(", chain(edit("2+"), InputAction.Fn(Fn.ASIN)).expression)
        val fromResult = apply(result("5", pre = "2+3"), InputAction.Fn(Fn.COS))
        assertEquals(InputState("cos("), fromResult)
        assertNull(fromResult.preEqualsExpression)
    }

    @Test
    fun constantsAndAnsRules() {
        assertEquals("π", apply(InputState(), InputAction.Pi).expression)
        assertEquals("2π", chain(edit("2"), InputAction.Pi).expression)
        assertEquals("e", apply(InputState(), InputAction.E).expression)
        assertEquals("2e", chain(edit("2"), InputAction.E).expression)
        assertEquals("ANS", apply(InputState(), InputAction.Ans).expression)
        assertEquals("2ANS", chain(edit("2"), InputAction.Ans).expression)

        // ANS is ignored everywhere when unavailable.
        assertEquals(InputState(), apply(InputState(), InputAction.Ans, hasAns = false))
        assertEquals(edit("2+3"), apply(edit("2+3"), InputAction.Ans, hasAns = false))
        val disabledResult = result("5", pre = "2+3")
        assertEquals(disabledResult, apply(disabledResult, InputAction.Ans, hasAns = false))

        assertEquals(InputState("π"), apply(result("5", pre = "2+3"), InputAction.Pi))
        assertEquals(InputState("e"), apply(result("5"), InputAction.E))
        assertEquals(InputState("ANS"), apply(result("5", pre = "2+3"), InputAction.Ans))
    }

    @Test
    fun insertValueRules() {
        assertEquals("5", apply(InputState(), InputAction.InsertValue("5")).expression)
        assertEquals("2×5", chain(edit("2"), InputAction.InsertValue("5")).expression)
        assertEquals("2+5", chain(edit("2+"), InputAction.InsertValue("5")).expression)
        assertEquals("π5", chain(edit("π"), InputAction.InsertValue("5")).expression)
        assertEquals("(5", chain(edit("("), InputAction.InsertValue("5")).expression)
        assertEquals("2×(−5)", chain(edit("2"), InputAction.InsertValue("(−5)")).expression)
        assertEquals("2+(−5)", chain(edit("2+"), InputAction.InsertValue("(−5)")).expression)
        assertEquals("5%2", chain(edit("5%"), InputAction.InsertValue("2")).expression)
        // `)` is a non-number VALUE token, so the literal is appended directly.
        assertEquals(
            "(2)1.5E-12",
            chain(edit("(2)"), InputAction.InsertValue("1.5E-12")).expression,
        )
        val fromResult = apply(result("5", pre = "2+3"), InputAction.InsertValue("7"))
        assertEquals(InputState("7"), fromResult)
        assertNull(fromResult.preEqualsExpression)
        assertEquals(
            InputState("(−5)"),
            apply(result("5", pre = "2+3"), InputAction.InsertValue("(−5)")),
        )
    }

    @Test
    fun backspaceRemovesWholeMultiCharTokens() {
        val cases = listOf(
            "sin(" to "",
            "cos(" to "",
            "tan(" to "",
            "asin(" to "",
            "acos(" to "",
            "atan(" to "",
            "ln(" to "",
            "log(" to "",
            "√(" to "",
            "∛(" to "",
            "ANS" to "",
            "2sin(" to "2",
            "2asin(" to "2",
            "2+cos(" to "2+",
            "1+log(" to "1+",
            "2√(" to "2",
            "2∛(" to "2",
            "5^2" to "5",
            "5^23" to "5^2",
            "(2)" to "(2",
            "2+π" to "2+",
            "2+3" to "2+",
            "1.5" to "1.",
            "2×−3" to "2×−",
            "1E-12" to "1E-1",
            "2×−" to "2×",
        )
        for ((before, after) in cases) {
            assertEquals(
                "backspace <$before>",
                after,
                chain(edit(before), InputAction.Backspace).expression,
            )
        }
        assertEquals(InputState(), apply(InputState(), InputAction.Backspace))
        assertEquals("", chain(edit("5"), InputAction.Backspace).expression)
    }

    @Test
    fun backspaceRestoresPreEqualsInResultMode() {
        val restored = apply(InputController.resultState("2+3", "5"), InputAction.Backspace)
        assertEquals(InputState("2+3"), restored)
        assertEquals(InputMode.EDITING, restored.mode)
        assertNull(restored.preEqualsExpression)
        assertEquals(InputState(), apply(result("5"), InputAction.Backspace))
    }

    @Test
    fun clearRules() {
        assertEquals(InputState(), apply(InputState(), InputAction.Clear))
        assertEquals(InputState(), apply(edit("2+3"), InputAction.Clear))
        assertEquals(
            InputState(),
            apply(result("5", pre = "2+3"), InputAction.Clear),
        )
    }

    @Test
    fun lengthCapBlocksGrowthButNotBackspaceOrClear() {
        val atCap = edit("1".repeat(120))
        assertEquals(atCap, apply(atCap, InputAction.Digit(5)))

        val underCap = edit("1".repeat(119))
        val appended = apply(underCap, InputAction.Digit(5))
        assertEquals(120, appended.expression.length)
        assertEquals(underCap.expression + "5", appended.expression)

        // Multi-character insertions are blocked when they would exceed the cap.
        assertEquals(underCap, apply(underCap, InputAction.Fn(Fn.SIN)))
        assertEquals(
            underCap,
            apply(underCap, InputAction.InsertValue("1234")),
        )

        // Exactly reaching 120 is allowed.
        val nearlyFull = edit("2+" + "1".repeat(117))
        assertEquals(119, nearlyFull.expression.length)
        val allowed = apply(nearlyFull, InputAction.Percent)
        assertEquals(120, allowed.expression.length)
        assertEquals(nearlyFull.expression + "%", allowed.expression)

        // Backspace and Clear are never blocked.
        assertEquals(119, apply(atCap, InputAction.Backspace).expression.length)
        assertEquals(InputState(), apply(atCap, InputAction.Clear))
    }

    @Test
    fun resultModeTransitions() {
        val fromResult = result("5", pre = "2+3")
        assertEquals(InputState("5+"), apply(fromResult, InputAction.Add))
        assertEquals(InputState("5−"), apply(fromResult, InputAction.Subtract))
        assertEquals(InputState("5×"), apply(fromResult, InputAction.Multiply))
        assertEquals(InputState("5÷"), apply(fromResult, InputAction.Divide))
        assertEquals(InputState("5^"), apply(fromResult, InputAction.Power))
        assertEquals(InputState("5%"), apply(fromResult, InputAction.Percent))
        assertEquals(InputState("5!"), apply(fromResult, InputAction.Factorial))
        assertEquals(InputState("5^2"), apply(fromResult, InputAction.Square))
        assertEquals(InputState("1÷(5)"), apply(fromResult, InputAction.Reciprocal))

        val negativeResult = result("(−5)", pre = "2−7")
        assertEquals(InputState("(−5)^2"), apply(negativeResult, InputAction.Square))
        assertEquals(InputState("(−5)+"), apply(negativeResult, InputAction.Add))
        assertEquals(InputState("(−5)%"), apply(negativeResult, InputAction.Percent))

        // New-expression actions clear preEqualsExpression.
        assertEquals(InputState("7"), apply(fromResult, InputAction.Digit(7)))
        assertEquals(InputState("0."), apply(fromResult, InputAction.Decimal))
        assertEquals(InputState("("), apply(fromResult, InputAction.LeftParen))
        assertEquals(InputState("sin("), apply(fromResult, InputAction.Fn(Fn.SIN)))
        assertEquals(InputState("π"), apply(fromResult, InputAction.Pi))
        assertEquals(InputState("e"), apply(fromResult, InputAction.E))
        assertEquals(InputState("ANS"), apply(fromResult, InputAction.Ans))
        assertEquals(InputState("9"), apply(fromResult, InputAction.InsertValue("9")))

        // RightParen is ignored on a balanced result literal.
        assertEquals(fromResult, apply(fromResult, InputAction.RightParen))
        assertEquals(negativeResult, apply(negativeResult, InputAction.RightParen))
    }

    @Test
    fun literalRules() {
        assertEquals("(−5)", InputController.literal("-5"))
        assertEquals("(−1.5E-12)", InputController.literal("-1.5E-12"))
        assertEquals("5", InputController.literal("5"))
        assertEquals("0", InputController.literal("0"))
        assertEquals("1.5E-12", InputController.literal("1.5E-12"))
        assertEquals("0", InputController.literal("-0"))
        assertEquals("123456789.5", InputController.literal("123456789.5"))
        assertEquals("(−0.333333333333)", InputController.literal("-0.333333333333"))
    }

    @Test
    fun autoCloseAndUnclosedParens() {
        assertEquals("sin(30)", InputController.autoClose("sin(30"))
        assertEquals("2+(3×(4))", InputController.autoClose("2+(3×(4"))
        assertEquals("2+3", InputController.autoClose("2+3"))
        assertEquals("(2)", InputController.autoClose("(2)"))
        assertEquals("", InputController.autoClose(""))
        assertEquals("()", InputController.autoClose("("))
        assertEquals(0, InputController.unclosedParens(""))
        assertEquals(1, InputController.unclosedParens("sin(30"))
        assertEquals(2, InputController.unclosedParens("2+(3×(4"))
        assertEquals(0, InputController.unclosedParens("(2)"))
    }

    @Test
    fun resultStateRules() {
        assertEquals(
            InputState(expression = "5", mode = InputMode.RESULT, preEqualsExpression = "2+3"),
            InputController.resultState("2+3", "5"),
        )
        assertEquals(
            InputState(expression = "(−5)", mode = InputMode.RESULT, preEqualsExpression = "2−7"),
            InputController.resultState("2−7", "-5"),
        )
        assertEquals(
            InputState(
                expression = "0.333333333333",
                mode = InputMode.RESULT,
                preEqualsExpression = "1÷3",
            ),
            InputController.resultState("1÷3", "0.333333333333"),
        )
        assertEquals(
            InputState(
                expression = "1.5E-12",
                mode = InputMode.RESULT,
                preEqualsExpression = "3÷2E12",
            ),
            InputController.resultState("3÷2E12", "1.5E-12"),
        )
    }

    @Test
    fun integrationEqualsContinueAndSquare() {
        val typed = editChain(InputAction.Digit(2), InputAction.Add, InputAction.Digit(3))
        assertEquals("2+3", typed.expression)
        val canonical = evaluate(InputController.autoClose(typed.expression))
        assertEquals("5", canonical)
        val committed = InputController.resultState(typed.expression, canonical)
        assertEquals(InputState("5", InputMode.RESULT, "2+3"), committed)

        val continued = chain(committed, InputAction.Multiply, InputAction.Digit(2))
        assertEquals("5×2", continued.expression)
        assertEquals(InputMode.EDITING, continued.mode)
        assertEquals("10", evaluate(continued.expression))

        // Square appends `^2` to the VALUE `5`, yielding `−5^2`; unary minus
        // binds looser than `^`, so this evaluates to −25, not 25.
        val negativeSquare = editChain(
            InputAction.Subtract,
            InputAction.Digit(5),
            InputAction.Square,
        )
        assertEquals("−5^2", negativeSquare.expression)
        assertEquals("-25", evaluate(negativeSquare.expression))

        val negativeResult = InputController.resultState("2−7", evaluate("2−7"))
        assertEquals("(−5)", negativeResult.expression)
        val squared = chain(negativeResult, InputAction.Square)
        assertEquals("(−5)^2", squared.expression)
        assertEquals("25", evaluate(squared.expression))
    }

    @Test
    fun integrationReciprocalPercentTrigAndAns() {
        val reciprocal = chain(edit("2+3"), InputAction.Reciprocal)
        assertEquals("1÷(2+3)", reciprocal.expression)
        assertEquals("0.2", evaluate(reciprocal.expression))

        val percent = editChain(
            InputAction.Digit(5),
            InputAction.Digit(0),
            InputAction.Add,
            InputAction.Digit(1),
            InputAction.Digit(0),
            InputAction.Percent,
        )
        assertEquals("50+10%", percent.expression)
        assertEquals("55", evaluate(percent.expression))

        val trig = editChain(
            InputAction.Fn(Fn.SIN),
            InputAction.Digit(3),
            InputAction.Digit(0),
        )
        assertEquals("sin(30", trig.expression)
        assertEquals("sin(30)", InputController.autoClose(trig.expression))
        assertEquals("0.5", evaluate(InputController.autoClose(trig.expression)))

        val inserted = chain(edit("2"), InputAction.InsertValue(InputController.literal("-5")))
        assertEquals("2×(−5)", inserted.expression)
        assertEquals("-10", evaluate(inserted.expression))

        val withAns = editChain(InputAction.Ans, InputAction.Add, InputAction.Digit(1))
        assertEquals("ANS+1", withAns.expression)
        assertEquals("6", evaluate("ANS+1", BigDecimal("5")))
    }
}
