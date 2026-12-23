package com.materialapps.calc.state

import com.materialapps.calc.data.AppSettings
import com.materialapps.calc.data.HistoryEntry
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.CalcError
import com.materialapps.calc.engine.EvalResult
import com.materialapps.calc.engine.Evaluator
import com.materialapps.calc.engine.Fn
import com.materialapps.calc.engine.InputAction
import com.materialapps.calc.engine.InputMode
import com.materialapps.calc.engine.InputState
import com.materialapps.calc.engine.NumberFormatConfig
import com.materialapps.calc.engine.NumberFormatter
import com.materialapps.calc.engine.ParseResult
import com.materialapps.calc.engine.Parser
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorReducerTest {

    private fun reduce(
        state: CalculatorUiState,
        vararg actions: InputAction,
    ): CalculatorUiState = actions.fold(state) { acc, action ->
        CalculatorReducer.onAction(acc, action)
    }

    private fun typed(vararg actions: InputAction): CalculatorUiState =
        reduce(CalculatorUiState(), *actions)

    private fun rawOf(expression: String, unit: AngleUnit = AngleUnit.DEG): BigDecimal {
        val parsed = Parser.parse(expression)
        assertTrue("parse failed for <$expression>: $parsed", parsed is ParseResult.Success)
        val result = Evaluator.evaluate((parsed as ParseResult.Success).expr, unit)
        assertTrue("eval failed for <$expression>: $result", result is EvalResult.Success)
        return (result as EvalResult.Success).value
    }

    private fun assertDecimal(expected: String, actual: BigDecimal?) {
        assertTrue(
            "expected $expected but was $actual",
            actual != null && actual.compareTo(BigDecimal(expected)) == 0,
        )
    }

    @Test
    fun typingShowsPreviewAndEqualsCommits() {
        val typed = reduce(
            CalculatorUiState(),
            InputAction.Digit(2),
            InputAction.Add,
            InputAction.Digit(3),
        )
        assertEquals("2+3", typed.input.expression)
        assertEquals(InputMode.EDITING, typed.input.mode)
        assertEquals("5", typed.preview)
        assertDecimal("5", typed.currentRaw)
        assertNull(typed.resultText)
        assertNull(typed.error)
        assertNull(typed.committedExpression)

        val committed = CalculatorReducer.onEquals(typed, 1000L)
        assertEquals("5", committed.resultText)
        assertEquals(InputMode.RESULT, committed.input.mode)
        assertEquals("5", committed.input.expression)
        assertEquals("2+3", committed.input.preEqualsExpression)
        assertEquals("2+3", committed.committedExpression)
        assertEquals("2+3", CalculatorReducer.displayExpression(committed))
        assertEquals("5", committed.ansValue)
        assertNull(committed.preview)
        assertDecimal("5", committed.currentRaw)
        assertEquals(
            listOf(HistoryEntry("2+3", "5", "5", 1000L)),
            committed.history,
        )
    }

    @Test
    fun bareNumberEqualsSkipsHistory() {
        val committed = CalculatorReducer.onEquals(typed(InputAction.Digit(5)), 42L)
        assertEquals("5", committed.resultText)
        assertEquals("5", committed.input.expression)
        assertEquals("5", committed.input.preEqualsExpression)
        assertEquals("5", committed.committedExpression)
        assertEquals("5", committed.ansValue)
        assertTrue(committed.history.isEmpty())

        val negative = CalculatorReducer.onEquals(
            typed(InputAction.Subtract, InputAction.Digit(5)),
            43L,
        )
        assertEquals("−5", negative.resultText)
        assertEquals("(−5)", negative.input.expression)
        assertEquals("−5", negative.input.preEqualsExpression)
        assertEquals("-5", negative.ansValue)
        assertTrue(negative.history.isEmpty())
    }

    @Test
    fun continueAfterEqualsStartsFromResultLiteral() {
        val committed = CalculatorReducer.onEquals(
            typed(InputAction.Digit(2), InputAction.Add, InputAction.Digit(3)),
            1000L,
        )
        val continued = reduce(committed, InputAction.Multiply, InputAction.Digit(2))
        assertEquals("5×2", continued.input.expression)
        assertEquals(InputMode.EDITING, continued.input.mode)
        assertNull(continued.input.preEqualsExpression)
        assertEquals("10", continued.preview)
        assertDecimal("10", continued.currentRaw)
        assertNull(continued.resultText)
        assertNull(continued.committedExpression)

        val fresh = reduce(committed, InputAction.Digit(7))
        assertEquals("7", fresh.input.expression)
        assertEquals(InputMode.EDITING, fresh.input.mode)
        assertEquals("7", fresh.preview)
        assertDecimal("7", fresh.currentRaw)
    }

    @Test
    fun autoCloseOnEqualsAndBackspaceRestoresPreEquals() {
        val typed = reduce(
            CalculatorUiState(),
            InputAction.Fn(Fn.SIN),
            InputAction.Digit(3),
            InputAction.Digit(0),
        )
        assertEquals("sin(30", typed.input.expression)
        assertNull(typed.preview)
        assertNull(typed.currentRaw)

        val committed = CalculatorReducer.onEquals(typed, 2000L)
        assertEquals("0.5", committed.resultText)
        assertEquals("sin(30)", committed.committedExpression)
        assertEquals("sin(30)", CalculatorReducer.displayExpression(committed))
        assertEquals(InputMode.RESULT, committed.input.mode)
        assertEquals("0.5", committed.input.expression)
        assertEquals("sin(30", committed.input.preEqualsExpression)
        assertEquals(
            listOf(HistoryEntry("sin(30)", "0.5", "0.5", 2000L)),
            committed.history,
        )
        assertEquals(rawOf("sin(30)"), committed.currentRaw)
        assertEquals(NumberFormatter.canonicalRaw(rawOf("sin(30)")), committed.ansValue)

        val restored = CalculatorReducer.onAction(committed, InputAction.Backspace)
        assertEquals(InputMode.EDITING, restored.input.mode)
        assertEquals("sin(30", restored.input.expression)
        assertNull(restored.input.preEqualsExpression)
        assertNull(restored.resultText)
        assertNull(restored.committedExpression)
        assertNull(restored.preview)
        assertNull(restored.currentRaw)
        assertEquals(committed.history, restored.history)
        assertEquals(committed.ansValue, restored.ansValue)
    }

    @Test
    fun divisionByZeroShowsErrorAndNextInputClearsIt() {
        val typed = reduce(
            CalculatorUiState(ansValue = "7"),
            InputAction.Digit(1),
            InputAction.Divide,
            InputAction.Digit(0),
        )
        assertEquals("1÷0", typed.input.expression)
        assertNull(typed.preview)
        assertNull(typed.currentRaw)
        assertNull(typed.error)

        val error = CalculatorReducer.onEquals(typed, 3000L)
        assertEquals(CalcError.DIVISION_BY_ZERO, error.error)
        assertNull(error.resultText)
        assertNull(error.preview)
        assertNull(error.committedExpression)
        assertNull(error.currentRaw)
        assertEquals(InputMode.EDITING, error.input.mode)
        assertEquals("1÷0", error.input.expression)
        assertTrue(error.history.isEmpty())
        assertEquals("7", error.ansValue)

        val cleared = CalculatorReducer.onAction(error, InputAction.Digit(5))
        assertNull(cleared.error)
        assertEquals("1÷5", cleared.input.expression)
        assertEquals("0.2", cleared.preview)
        assertDecimal("0.2", cleared.currentRaw)
        assertEquals("7", cleared.ansValue)
    }

    @Test
    fun equalsIsIgnoredWhenEmptyOrIncomplete() {
        val empty = CalculatorUiState()
        assertEquals(empty, CalculatorReducer.onEquals(empty, 1L))

        val dangling = typed(InputAction.Digit(2), InputAction.Add)
        assertEquals("2+", dangling.input.expression)
        assertNull(dangling.preview)
        assertNull(dangling.currentRaw)
        assertEquals(dangling, CalculatorReducer.onEquals(dangling, 1L))

        // ANS unavailable: the key is ignored, leaving the expression empty.
        val ansUnavailable = typed(InputAction.Ans)
        assertEquals("", ansUnavailable.input.expression)
        assertEquals(ansUnavailable, CalculatorReducer.onEquals(ansUnavailable, 1L))

        // An explicit ANS token evaluates to Incomplete while no ANS is stored.
        val explicitAns = CalculatorUiState(input = InputState(expression = "ANS"))
        assertEquals(explicitAns, CalculatorReducer.onEquals(explicitAns, 1L))
    }

    @Test
    fun previewStaysBlankWhileExpressionIsInvalid() {
        val dangling = typed(InputAction.Digit(2), InputAction.Add)
        assertNull(dangling.preview)
        assertNull(dangling.currentRaw)
        assertNull(dangling.error)

        val divZero = typed(InputAction.Digit(1), InputAction.Divide, InputAction.Digit(0))
        assertNull(divZero.preview)
        assertNull(divZero.currentRaw)
        assertNull(divZero.error)

        val domain = reduce(
            CalculatorUiState(),
            InputAction.Fn(Fn.LN),
            InputAction.Digit(0),
            InputAction.RightParen,
        )
        assertEquals("ln(0)", domain.input.expression)
        assertNull(domain.preview)
        assertNull(domain.currentRaw)
        assertNull(domain.error)

        val domainError = CalculatorReducer.onEquals(domain, 5L)
        assertEquals(CalcError.DOMAIN, domainError.error)
        assertTrue(domainError.history.isEmpty())
    }

    @Test
    fun percentPreviewAndCommit() {
        val typed = reduce(
            CalculatorUiState(),
            InputAction.Digit(1),
            InputAction.Digit(0),
            InputAction.Digit(0),
            InputAction.Add,
            InputAction.Digit(1),
            InputAction.Digit(0),
            InputAction.Percent,
        )
        assertEquals("100+10%", typed.input.expression)
        assertEquals("110", typed.preview)
        assertDecimal("110", typed.currentRaw)
        assertNull(typed.error)

        val committed = CalculatorReducer.onEquals(typed, 4000L)
        assertEquals("110", committed.resultText)
        assertEquals("110", committed.ansValue)
        assertEquals("100+10%", committed.committedExpression)
        assertEquals(
            listOf(HistoryEntry("100+10%", "110", "110", 4000L)),
            committed.history,
        )
    }

    @Test
    fun ansKeepsRawPrecisionAndIsReusedAtFullPrecision() {
        val committed = CalculatorReducer.onEquals(
            typed(InputAction.Digit(1), InputAction.Divide, InputAction.Digit(3)),
            5000L,
        )
        assertEquals("0.333333333333", committed.resultText)
        assertEquals("1÷3", committed.committedExpression)
        assertEquals("0.3333333333333333333333333333333333", committed.ansValue)
        assertEquals("0.333333333333", committed.history.single().rawValue)

        val reused = reduce(
            committed,
            InputAction.Ans,
            InputAction.Multiply,
            InputAction.Digit(3),
        )
        assertEquals("ANS×3", reused.input.expression)
        assertEquals(InputMode.EDITING, reused.input.mode)
        assertEquals("1", reused.preview)
        assertEquals(
            "0.9999999999999999999999999999999999",
            NumberFormatter.canonicalRaw(reused.currentRaw!!),
        )

        val second = CalculatorReducer.onEquals(reused, 6000L)
        assertEquals("1", second.resultText)
        assertEquals("ANS×3", second.committedExpression)
        assertEquals("0.9999999999999999999999999999999999", second.ansValue)
        assertEquals(
            listOf(
                HistoryEntry("ANS×3", "1", "1", 6000L),
                HistoryEntry("1÷3", "0.333333333333", "0.333333333333", 5000L),
            ),
            second.history,
        )
    }

    @Test
    fun memoryOperationsUseCurrentRawValue() {
        val typed = reduce(
            CalculatorUiState(),
            InputAction.Digit(2),
            InputAction.Add,
            InputAction.Digit(3),
        )
        assertEquals("5", typed.preview)
        assertFalse(typed.memoryActive)

        val stored = CalculatorReducer.memoryStore(typed)
        assertEquals("5", stored.memoryValue)
        assertTrue(stored.memoryActive)

        val ten = reduce(
            stored,
            InputAction.Clear,
            InputAction.Digit(1),
            InputAction.Digit(0),
        )
        assertEquals("10", ten.input.expression)
        assertEquals("10", ten.preview)
        assertEquals("5", ten.memoryValue)

        val added = CalculatorReducer.memoryAdd(ten)
        assertEquals("15", added.memoryValue)

        val subtracted = CalculatorReducer.memorySubtract(ten.copy(memoryValue = "15"))
        assertEquals("5", subtracted.memoryValue)

        // Recall from RESULT mode starts a new expression with the memory literal.
        val result = CalculatorReducer.onEquals(typed, 1L)
        val recalled = CalculatorReducer.memoryRecall(result.copy(memoryValue = "15"))
        assertEquals("15", recalled.input.expression)
        assertEquals(InputMode.EDITING, recalled.input.mode)
        assertEquals("15", recalled.preview)
        assertDecimal("15", recalled.currentRaw)

        // Recall from EDITING appends through InputController's InsertValue rule.
        val pending = reduce(
            result.copy(memoryValue = "5"),
            InputAction.Clear,
            InputAction.Digit(2),
            InputAction.Add,
        )
        assertEquals("2+", pending.input.expression)
        val appended = CalculatorReducer.memoryRecall(pending)
        assertEquals("2+5", appended.input.expression)
        assertEquals("7", appended.preview)

        // Negative memory recalls wrapped in parentheses.
        val negativeRecall = CalculatorReducer.memoryRecall(result.copy(memoryValue = "-5"))
        assertEquals("(−5)", negativeRecall.input.expression)
        assertEquals("−5", negativeRecall.preview)

        // Memory 0 inserts "0".
        val zeroRecall = CalculatorReducer.memoryRecall(result)
        assertEquals("0", zeroRecall.input.expression)
        assertEquals("0", zeroRecall.preview)

        // MC resets to 0 even when there is no current value.
        val incomplete = typed(InputAction.Digit(2), InputAction.Add).copy(memoryValue = "9")
        val cleared = CalculatorReducer.memoryClear(incomplete)
        assertEquals("0", cleared.memoryValue)
        assertFalse(cleared.memoryActive)
        assertEquals(incomplete.input, cleared.input)
    }

    @Test
    fun memoryStoreAddSubtractAreNoOpsWithoutPreviewValue() {
        val pending = reduce(
            CalculatorUiState(memoryValue = "7"),
            InputAction.Digit(2),
            InputAction.Add,
        )
        assertNull(pending.preview)
        assertNull(pending.currentRaw)
        assertEquals(pending, CalculatorReducer.memoryStore(pending))
        assertEquals(pending, CalculatorReducer.memoryAdd(pending))
        assertEquals(pending, CalculatorReducer.memorySubtract(pending))

        val empty = CalculatorUiState(memoryValue = "7")
        assertEquals(empty, CalculatorReducer.memoryStore(empty))
        assertEquals(empty, CalculatorReducer.memoryAdd(empty))
        assertEquals(empty, CalculatorReducer.memorySubtract(empty))
    }

    @Test
    fun historySelectDeleteClearAndRestore() {
        val entry = HistoryEntry("2+3", "5", "5", 123L)
        val result = CalculatorReducer.onEquals(
            typed(InputAction.Digit(1), InputAction.Add, InputAction.Digit(1)),
            99L,
        )
        val selectedFromResult = CalculatorReducer.historySelect(result, entry)
        assertEquals("5", selectedFromResult.input.expression)
        assertEquals(InputMode.EDITING, selectedFromResult.input.mode)
        assertEquals("5", selectedFromResult.preview)
        assertNull(selectedFromResult.resultText)

        val pending = typed(InputAction.Digit(2), InputAction.Add)
        val selectedFromEditing = CalculatorReducer.historySelect(pending, entry)
        assertEquals("2+5", selectedFromEditing.input.expression)
        assertEquals("7", selectedFromEditing.preview)

        val negative = HistoryEntry("1−4", "−3", "-3", 124L)
        val negativeSelect = CalculatorReducer.historySelect(result, negative)
        assertEquals("(−3)", negativeSelect.input.expression)
        assertEquals("−3", negativeSelect.preview)

        val e1 = HistoryEntry("1", "1", "1", 1L)
        val e2 = HistoryEntry("2", "2", "2", 2L)
        val e3 = HistoryEntry("3", "3", "3", 3L)
        val withHistory = CalculatorUiState(history = listOf(e1, e2, e3))
        assertEquals(
            listOf(e1, e3),
            CalculatorReducer.historyDelete(withHistory, 1).history,
        )
        assertEquals(
            listOf(e1, e2, e3),
            CalculatorReducer.historyDelete(withHistory, 3).history,
        )
        assertEquals(
            listOf(e1, e2, e3),
            CalculatorReducer.historyDelete(withHistory, -1).history,
        )
        assertTrue(CalculatorReducer.historyClear(withHistory).history.isEmpty())

        val many = (1..250).map { HistoryEntry("$it", "$it", "$it", it.toLong()) }
        val restored = CalculatorReducer.historyRestore(withHistory, many)
        assertEquals(200, restored.history.size)
        assertEquals(many.take(200), restored.history)
        assertEquals(many[0], restored.history.first())
        assertEquals(many[199], restored.history.last())
    }

    @Test
    fun angleUnitToggleRecomputesPreviewAndKeepsCommittedResult() {
        val deg = reduce(
            CalculatorUiState(),
            InputAction.Fn(Fn.SIN),
            InputAction.Digit(3),
            InputAction.Digit(0),
            InputAction.RightParen,
        )
        assertEquals("sin(30)", deg.input.expression)
        assertEquals("0.5", deg.preview)

        val rad = CalculatorReducer.toggleAngleUnit(deg)
        assertEquals(AngleUnit.RAD, rad.angleUnit)
        assertEquals("−0.988031624093", rad.preview)

        val back = CalculatorReducer.toggleAngleUnit(rad)
        assertEquals(AngleUnit.DEG, back.angleUnit)
        assertEquals("0.5", back.preview)

        val committed = CalculatorReducer.onEquals(deg, 100L)
        assertEquals("0.5", committed.resultText)
        val radCommitted = CalculatorReducer.toggleAngleUnit(committed)
        assertEquals(AngleUnit.RAD, radCommitted.angleUnit)
        assertEquals("0.5", radCommitted.resultText)
        assertEquals("sin(30)", radCommitted.committedExpression)
        assertEquals("sin(30)", CalculatorReducer.displayExpression(radCommitted))
        assertEquals(rawOf("sin(30)"), radCommitted.currentRaw)
        assertEquals(committed.history, radCommitted.history)
    }

    @Test
    fun applyFormatReformatsResultAndPreview() {
        val comma = NumberFormatConfig(
            decimalSeparator = ',',
            grouping = false,
            groupingSeparator = '.',
        )
        val committed = CalculatorReducer.onEquals(
            reduce(
                CalculatorUiState(),
                InputAction.Digit(0),
                InputAction.Decimal,
                InputAction.Digit(5),
            ),
            10L,
        )
        assertEquals("0.5", committed.resultText)
        assertEquals("0.5", CalculatorReducer.displayExpression(committed))

        val reformatted = CalculatorReducer.applyFormat(committed, comma)
        assertEquals(comma, reformatted.format)
        assertEquals("0,5", reformatted.resultText)
        assertEquals("0,5", CalculatorReducer.displayExpression(reformatted))
        assertDecimal("0.5", reformatted.currentRaw)

        val editing = reduce(
            CalculatorUiState(),
            InputAction.Digit(1),
            InputAction.Decimal,
            InputAction.Digit(5),
            InputAction.Add,
            InputAction.Digit(2),
        )
        val editingComma = CalculatorReducer.applyFormat(editing, comma)
        assertEquals("1.5+2", editingComma.input.expression)
        assertEquals("1,5+2", CalculatorReducer.displayExpression(editingComma))
        assertEquals("3,5", editingComma.preview)
        assertDecimal("3.5", editingComma.currentRaw)

        // Changing only the angle unit keeps the format and recomputes the preview.
        val rad = CalculatorReducer.applyFormat(editing, comma, AngleUnit.RAD)
        assertEquals(AngleUnit.RAD, rad.angleUnit)
        assertEquals(comma, rad.format)
        assertEquals("3,5", rad.preview)
    }

    @Test
    fun commitWithCommaFormatStoresDisplayStringsAndCanonicalRaw() {
        val comma = NumberFormatConfig(
            decimalSeparator = ',',
            grouping = true,
            groupingSeparator = '.',
        )
        val state = reduce(
            CalculatorUiState(format = comma),
            InputAction.Digit(1),
            InputAction.Decimal,
            InputAction.Digit(5),
            InputAction.Add,
            InputAction.Digit(2),
        )
        assertEquals("1.5+2", state.input.expression)
        assertEquals("3,5", state.preview)

        val committed = CalculatorReducer.onEquals(state, 7000L)
        assertEquals("3,5", committed.resultText)
        assertEquals("1.5+2", committed.committedExpression)
        assertEquals("1,5+2", CalculatorReducer.displayExpression(committed))
        assertEquals(
            listOf(HistoryEntry("1,5+2", "3,5", "3.5", 7000L)),
            committed.history,
        )
        assertEquals("3.5", committed.ansValue)
    }

    @Test
    fun commaFormatReusesCanonicalHistoryAndMemoryWithDisplaySeparator() {
        val comma = NumberFormatConfig(
            decimalSeparator = ',',
            grouping = true,
            groupingSeparator = '.',
        )
        val entry = HistoryEntry("1,5+2", "3,5", "3.5", 10L)
        val result = CalculatorReducer.onEquals(
            reduce(
                CalculatorUiState(format = comma),
                InputAction.Digit(1),
                InputAction.Add,
                InputAction.Digit(1),
            ),
            20L,
        )
        // History reuse inserts the canonical rawValue; display maps '.' to ','.
        val selected = CalculatorReducer.historySelect(result, entry)
        assertEquals("3.5", selected.input.expression)
        assertEquals("3,5", CalculatorReducer.displayExpression(selected))
        assertEquals("3,5", selected.preview)
        assertEquals(InputMode.EDITING, selected.input.mode)

        // Memory recall uses the canonical memory value and shows the comma separator.
        val recalled = CalculatorReducer.memoryRecall(
            selected.copy(input = InputState(), memoryValue = "-1.5"),
        )
        assertEquals("(−1.5)", recalled.input.expression)
        assertEquals("(−1,5)", CalculatorReducer.displayExpression(recalled))
        assertEquals("−1,5", recalled.preview)

        // Appending a history value in editing mode keeps the canonical expression.
        val pending = reduce(
            CalculatorUiState(format = comma),
            InputAction.Digit(2),
            InputAction.Add,
        )
        val appended = CalculatorReducer.historySelect(pending, entry)
        assertEquals("2+3.5", appended.input.expression)
        assertEquals("2+3,5", CalculatorReducer.displayExpression(appended))
        assertEquals("5,5", appended.preview)

        // Scientific notation keeps the comma in the mantissa only.
        val tiny = CalculatorReducer.historySelect(
            CalculatorUiState(format = comma),
            HistoryEntry("x", "1,5E-12", "1.5E-12", 11L),
        )
        assertEquals("1,5E-12", CalculatorReducer.displayExpression(tiny))
        assertEquals("1,5E-12", tiny.preview)
    }

    @Test
    fun scientificAndInverseTogglesFlipFlags() {
        val state = CalculatorUiState()
        assertFalse(state.scientific)
        assertFalse(state.inverse)

        val scientific = CalculatorReducer.toggleScientific(state)
        assertTrue(scientific.scientific)
        assertFalse(scientific.inverse)

        val inverse = CalculatorReducer.toggleInverse(scientific)
        assertTrue(inverse.scientific)
        assertTrue(inverse.inverse)

        assertFalse(CalculatorReducer.toggleInverse(inverse).inverse)
        assertFalse(CalculatorReducer.toggleScientific(scientific).scientific)
    }

    @Test
    fun equalsAgainInResultModeIsIdempotent() {
        val committed = CalculatorReducer.onEquals(
            typed(InputAction.Digit(1), InputAction.Add, InputAction.Digit(1)),
            1000L,
        )
        assertEquals("2", committed.resultText)
        assertEquals(1, committed.history.size)

        val again = CalculatorReducer.onEquals(committed, 2000L)
        assertEquals("2", again.resultText)
        assertEquals(committed.history, again.history)
        assertEquals(1, again.history.size)
        assertEquals("2", again.ansValue)
        assertEquals(committed.input, again.input)
        assertEquals("1+1", again.committedExpression)
        assertDecimal("2", again.currentRaw)
        assertEquals(committed, again)
    }

    @Test
    fun clearKeepsAnsMemoryAndHistory() {
        val committed = CalculatorReducer.onEquals(
            typed(InputAction.Digit(2), InputAction.Add, InputAction.Digit(3)),
            1000L,
        ).copy(memoryValue = "9")
        val cleared = CalculatorReducer.onAction(committed, InputAction.Clear)
        assertEquals(InputState(), cleared.input)
        assertEquals("5", cleared.ansValue)
        assertEquals("9", cleared.memoryValue)
        assertEquals(committed.history, cleared.history)
        assertNull(cleared.resultText)
        assertNull(cleared.preview)
        assertNull(cleared.committedExpression)
        assertNull(cleared.currentRaw)
        assertNull(cleared.error)
    }

    @Test
    fun anyActionClearsErrorEvenWhenIgnored() {
        val errorState = CalculatorReducer.onEquals(
            typed(InputAction.Digit(1), InputAction.Divide, InputAction.Digit(0)),
            1000L,
        )
        assertEquals(CalcError.DIVISION_BY_ZERO, errorState.error)

        // ANS is disabled while unavailable, so the action is ignored but still clears the error.
        val afterIgnored = CalculatorReducer.onAction(errorState, InputAction.Ans)
        assertNull(afterIgnored.error)
        assertEquals("1÷0", afterIgnored.input.expression)
        assertEquals(InputMode.EDITING, afterIgnored.input.mode)
        assertNull(afterIgnored.resultText)
    }

    @Test
    fun displayExpressionUsesCommittedOrRestoredExpressionInResultMode() {
        assertEquals("1,5+2", CalculatorReducer.displayExpression("1.5+2", ','))
        assertEquals("1.5+2", CalculatorReducer.displayExpression("1.5+2", '.'))

        val result = InputState(
            expression = "5",
            mode = InputMode.RESULT,
            preEqualsExpression = "2+3",
        )
        val state = CalculatorUiState(input = result)
        assertEquals("2+3", CalculatorReducer.displayExpression(state))

        val withCommitted = state.copy(committedExpression = "sin(30)")
        assertEquals("sin(30)", CalculatorReducer.displayExpression(withCommitted))

        val commaState = CalculatorUiState(
            input = InputState(expression = "1.5+2"),
            format = NumberFormatConfig(decimalSeparator = ',', grouping = false),
        )
        assertEquals("1,5+2", CalculatorReducer.displayExpression(commaState))
    }

    @Test
    fun initialStateUsesSettingsFormatAndHistoryCap() {
        val settings = AppSettings(
            angleUnit = AngleUnit.RAD,
            scientificDefault = true,
            haptics = false,
            memoryValue = "7",
            ansValue = "3.5",
        )
        val format = NumberFormatConfig(
            decimalSeparator = ',',
            grouping = false,
            groupingSeparator = '.',
        )
        val history = (1..250).map { HistoryEntry("$it", "$it", "$it", it.toLong()) }

        val state = CalculatorReducer.initialState(settings, format, history)
        assertEquals(AngleUnit.RAD, state.angleUnit)
        assertEquals(format, state.format)
        assertTrue(state.scientific)
        assertFalse(state.inverse)
        assertEquals("3.5", state.ansValue)
        assertTrue(state.hasAns)
        assertEquals("7", state.memoryValue)
        assertTrue(state.memoryActive)
        assertFalse(state.hapticsEnabled)
        assertEquals(200, state.history.size)
        assertEquals(history.take(200), state.history)
        assertEquals(InputState(), state.input)
        assertNull(state.preview)
        assertNull(state.resultText)
        assertNull(state.error)
        assertNull(state.committedExpression)
        assertNull(state.currentRaw)

        val defaults = CalculatorReducer.initialState(
            AppSettings(memoryValue = "", ansValue = ""),
            NumberFormatConfig(),
        )
        assertEquals("0", defaults.memoryValue)
        assertFalse(defaults.memoryActive)
        assertEquals("", defaults.ansValue)
        assertFalse(defaults.hasAns)
        assertFalse(defaults.scientific)
        assertTrue(defaults.hapticsEnabled)
        assertTrue(defaults.history.isEmpty())
    }

    @Test
    fun clearAnsClearsAnsAndKeepsExpressionHistoryAndMemory() {
        val entry = HistoryEntry("1+1", "2", "2", 42L)
        val state = reduce(
            CalculatorUiState(ansValue = "5", memoryValue = "9", history = listOf(entry)),
            InputAction.Digit(2),
            InputAction.Add,
            InputAction.Digit(3),
        )
        assertEquals("2+3", state.input.expression)
        assertEquals("5", state.preview)
        assertTrue(state.hasAns)

        val cleared = CalculatorReducer.clearAns(state)
        assertEquals("", cleared.ansValue)
        assertFalse(cleared.hasAns)
        assertEquals("2+3", cleared.input.expression)
        assertEquals(state.input, cleared.input)
        assertEquals(state.preview, cleared.preview)
        assertEquals(state.currentRaw, cleared.currentRaw)
        assertEquals("9", cleared.memoryValue)
        assertEquals(listOf(entry), cleared.history)
        assertEquals(state.copy(ansValue = ""), cleared)

        // Clearing again is a no-op.
        assertEquals(cleared, CalculatorReducer.clearAns(cleared))
    }

    @Test
    fun transitionsDoNotMutatePreviousState() {
        val before = typed(InputAction.Digit(2), InputAction.Add, InputAction.Digit(3))
        val snapshot = before.copy()
        val after = CalculatorReducer.onAction(before, InputAction.Add)
        assertEquals(snapshot, before)
        assertEquals("2+3+", after.input.expression)
        assertNull(after.preview)
        assertNull(after.currentRaw)
    }
}
