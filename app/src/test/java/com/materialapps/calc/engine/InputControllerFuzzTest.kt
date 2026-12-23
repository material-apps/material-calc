package com.materialapps.calc.engine

import java.math.BigDecimal
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Randomized state-machine invariants for [InputController] (spec §6–§7)
 * plus deterministic result-mode continuation and auto-close checks.
 *
 * After every action the expression must remain a canonical token sequence
 * (no ASCII `*`/`/`, ASCII `-` only inside exponents), stay within the
 * 120-character cap, parse without throwing, evaluate without throwing when
 * parse succeeds, and keep RESULT mode paired with a pre-equals snapshot.
 */
class InputControllerFuzzTest {

    private val insertLiterals = listOf("5", "(−5)", "1.5E-12", "0")
    private val canonicalResults = listOf("5", "-5", "1.5E-12", "0", "1000000", "0.333333333333")
    private val originalExpressions = listOf("", "2+3", "sin(30", "1÷3", "2+(3×(4", "(2)")
    private val limit = BigDecimal("1e1000")
    private val exponentPattern = Regex("E[+-]?\\d*")
    private val allowedChars = "0123456789.+-−×÷^()%!πeE√∛sincotalgANS"

    private val actionPool: List<InputAction> =
        (0..9).map { InputAction.Digit(it) } +
            listOf(
                InputAction.Decimal,
                InputAction.Add,
                InputAction.Subtract,
                InputAction.Multiply,
                InputAction.Divide,
                InputAction.Power,
                InputAction.Percent,
                InputAction.Factorial,
                InputAction.LeftParen,
                InputAction.RightParen,
                InputAction.Square,
                InputAction.Reciprocal,
            ) +
            Fn.values().map { InputAction.Fn(it) } +
            listOf(InputAction.Pi, InputAction.E, InputAction.Ans) +
            insertLiterals.map { InputAction.InsertValue(it) } +
            listOf(InputAction.Backspace, InputAction.Clear)

    private fun assertInvariants(state: InputState, context: String) {
        val expression = state.expression
        assertTrue(
            "$context: expression length ${expression.length} > 120 for <$expression>",
            expression.length <= 120,
        )
        for (c in expression) {
            assertTrue(
                "$context: non-canonical char '$c' (U+${c.code.toString(16)}) in <$expression>",
                c in allowedChars,
            )
        }
        assertFalse("$context: ASCII '*' in <$expression>", expression.contains('*'))
        assertFalse("$context: ASCII '/' in <$expression>", expression.contains('/'))
        val outsideExponents = exponentPattern.replace(expression, "")
        assertFalse(
            "$context: ASCII '-' outside an exponent in <$expression>",
            outsideExponents.contains('-'),
        )

        val parsed = Parser.parse(expression)
        if (parsed is ParseResult.Success) {
            val evaluated = Evaluator.evaluate(parsed.expr, AngleUnit.DEG, BigDecimal("2.5"))
            when (evaluated) {
                is EvalResult.Success -> assertTrue(
                    "$context: out-of-bound value ${evaluated.value} for <$expression>",
                    evaluated.value.abs() <= limit,
                )

                is EvalResult.Failure -> assertTrue(
                    "$context: unexpected eval error ${evaluated.error} for <$expression>",
                    evaluated.error in CalcError.values(),
                )
            }
        }
        if (state.mode == InputMode.RESULT) {
            assertTrue(
                "$context: RESULT mode without preEqualsExpression for <$expression>",
                state.preEqualsExpression != null,
            )
        }
    }

    @Test
    fun randomActionSequencesPreserveEveryStepInvariant() {
        val random = Random(20261225)
        repeat(300) { seq ->
            var state = if (random.nextInt(4) == 0) {
                val original = originalExpressions[random.nextInt(originalExpressions.size)]
                val canonical = canonicalResults[random.nextInt(canonicalResults.size)]
                InputController.resultState(original, canonical)
            } else {
                InputState()
            }
            assertInvariants(state, "seq $seq initial")
            val actionCount = 1 + random.nextInt(80)
            repeat(actionCount) { step ->
                val action = actionPool[random.nextInt(actionPool.size)]
                val hasAns = random.nextBoolean()
                state = InputController.apply(state, action, hasAns)
                assertInvariants(state, "seq $seq step $step action $action")
            }
        }
    }

    @Test
    fun resultModeContinuationFromNegativeResult() {
        val base = InputController.resultState("2+3", "-5")
        assertEquals(
            InputState(expression = "(−5)", mode = InputMode.RESULT, preEqualsExpression = "2+3"),
            base,
        )

        // Square continues from the result literal and evaluates to 25.
        val squared = InputController.apply(base, InputAction.Square)
        assertEquals(InputState("(−5)^2"), squared)
        assertEquals(InputMode.EDITING, squared.mode)
        assertNull(squared.preEqualsExpression)
        val parsedSquared = Parser.parse(squared.expression)
        assertTrue("parse <${squared.expression}>: $parsedSquared", parsedSquared is ParseResult.Success)
        val evaluatedSquared = Evaluator.evaluate(
            (parsedSquared as ParseResult.Success).expr,
            AngleUnit.DEG,
        )
        assertTrue("eval <${squared.expression}>: $evaluatedSquared", evaluatedSquared is EvalResult.Success)
        val squaredValue = (evaluatedSquared as EvalResult.Success).value
        assertEquals(0, squaredValue.compareTo(BigDecimal("25")))
        assertEquals("25", NumberFormatter.canonical(squaredValue))

        // Add and Backspace branch independently from the same RESULT state.
        val added = InputController.apply(base, InputAction.Add)
        assertEquals(InputState("(−5)+"), added)
        assertEquals(InputMode.EDITING, added.mode)
        assertNull(added.preEqualsExpression)

        val restored = InputController.apply(base, InputAction.Backspace)
        assertEquals(InputState("2+3"), restored)
        assertEquals(InputMode.EDITING, restored.mode)
        assertNull(restored.preEqualsExpression)
    }

    @Test
    fun autoCloseAlwaysBalancesRandomExpressions() {
        val random = Random(20261226)
        repeat(250) { seq ->
            var state = InputState()
            val actionCount = 1 + random.nextInt(80)
            repeat(actionCount) {
                val action = actionPool[random.nextInt(actionPool.size)]
                state = InputController.apply(state, action, random.nextBoolean())
            }
            val closed = InputController.autoClose(state.expression)
            assertTrue(
                "seq $seq: autoClose(<${state.expression}>) = <$closed>",
                InputController.unclosedParens(closed) == 0,
            )
            assertTrue(
                "seq $seq: autoClose must only append characters",
                closed.startsWith(state.expression),
            )
        }

        for (sample in listOf("", "(", "(((", "sin(30", "2+(3×(4", "1÷((2+3", "2+3", "(2)")) {
            val closed = InputController.autoClose(sample)
            assertTrue("sample <$sample>", InputController.unclosedParens(closed) == 0)
        }
    }
}
