package com.materialapps.calc.state

import com.materialapps.calc.data.AppSettings
import com.materialapps.calc.data.HistoryEntry
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.CalcError
import com.materialapps.calc.engine.InputAction
import com.materialapps.calc.engine.InputMode
import com.materialapps.calc.engine.InputState
import com.materialapps.calc.engine.NumberFormatConfig
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateSnapshotTest {

    private val commaFormat = NumberFormatConfig(
        decimalSeparator = ',',
        grouping = true,
        groupingSeparator = '.',
    )

    private fun base(history: List<HistoryEntry> = emptyList()): CalculatorUiState =
        CalculatorReducer.initialState(
            settings = AppSettings(angleUnit = AngleUnit.DEG),
            format = commaFormat,
            history = history,
        )

    private fun reduce(
        state: CalculatorUiState,
        vararg actions: InputAction,
    ): CalculatorUiState = actions.fold(state) { acc, action ->
        CalculatorReducer.onAction(acc, action)
    }

    private fun resultState(): CalculatorUiState {
        val typed = reduce(
            CalculatorUiState(format = commaFormat),
            InputAction.Digit(1),
            InputAction.Divide,
            InputAction.Digit(2),
            InputAction.Add,
            InputAction.Digit(3),
        )
        val committed = CalculatorReducer.onEquals(typed, 1_700_000_000_000L)
        return committed.copy(
            angleUnit = AngleUnit.RAD,
            scientific = true,
            inverse = true,
        )
    }

    private fun editingState(): CalculatorUiState {
        val typed = reduce(
            CalculatorUiState(format = commaFormat),
            InputAction.Digit(1),
            InputAction.Divide,
            InputAction.Digit(4),
        )
        return CalculatorReducer.memoryStore(
            typed.copy(
                scientific = true,
                ansValue = "1.5E-12",
            ),
        )
    }

    @Test
    fun roundTripKeepsCommittedResultState() {
        val state = resultState()
        assertEquals(InputMode.RESULT, state.input.mode)
        assertEquals("3,5", state.resultText)
        val encoded = StateSnapshot.encode(state)
        val decoded = StateSnapshot.decode(encoded, commaFormat, base())
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(state.copy(currentRaw = null), restored.copy(currentRaw = null))
        assertNotNull(state.currentRaw)
        assertNotNull(restored.currentRaw)
        assertTrue(state.currentRaw!!.compareTo(restored.currentRaw) == 0)
    }

    @Test
    fun roundTripKeepsEditingPreviewAndMemory() {
        val state = editingState()
        assertEquals(InputMode.EDITING, state.input.mode)
        assertEquals("0,25", state.preview)
        val encoded = StateSnapshot.encode(state)
        val decoded = StateSnapshot.decode(encoded, commaFormat, base())
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(state.copy(currentRaw = null), restored.copy(currentRaw = null))
        assertNotNull(restored.currentRaw)
        assertEquals(0, BigDecimal("0.25").compareTo(restored.currentRaw))
    }

    @Test
    fun oversizedHistoryIsOmittedFromSnapshotAndFallsBackToBase() {
        val state = base(
            history = listOf(
                HistoryEntry("1+1", "2", "2".repeat(200_000), 1L),
            ),
        )
        val encoded = StateSnapshot.encode(state)
        assertNull(encoded[StateSnapshot.KEY_HISTORY])
        val fallback = listOf(HistoryEntry("3×3", "9", "9", 2L))
        val decoded = StateSnapshot.decode(encoded, commaFormat, base(history = fallback))
        assertNotNull(decoded)
        assertEquals(fallback, decoded!!.history)
    }

    @Test
    fun roundTripKeepsErrorStateAndEmptyAns() {
        val typed = reduce(
            CalculatorUiState(format = commaFormat),
            InputAction.Digit(1),
            InputAction.Divide,
            InputAction.Digit(0),
        )
        val errored = CalculatorReducer.onEquals(typed, 42L)
        assertEquals(CalcError.DIVISION_BY_ZERO, errored.error)
        val decoded = StateSnapshot.decode(
            StateSnapshot.encode(errored),
            commaFormat,
            base(),
        )
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(errored, restored)
        assertEquals("", restored.ansValue)
    }

    @Test
    fun decodeReDerivesFormatInsteadOfStoringIt() {
        val state = resultState()
        val encoded = StateSnapshot.encode(state)
        assertTrue(encoded.keys.none { it.contains("format") || it.contains("separator") })
        val otherFormat = NumberFormatConfig()
        val decoded = StateSnapshot.decode(encoded, otherFormat, base())
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(otherFormat, restored.format)
        // The saved raw value re-renders with the freshly derived format.
        assertEquals("3.5", restored.resultText)
        assertNotNull(restored.currentRaw)
        assertEquals(0, BigDecimal("3.5").compareTo(restored.currentRaw))
    }

    @Test
    fun decodeReformatsEditingPreviewWithNewFormat() {
        val state = editingState()
        assertEquals("0,25", state.preview)
        val decoded = StateSnapshot.decode(
            StateSnapshot.encode(state),
            NumberFormatConfig(),
            base(),
        )
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(NumberFormatConfig(), restored.format)
        assertEquals("0.25", restored.preview)
        assertEquals(0, BigDecimal("0.25").compareTo(restored.currentRaw))
    }

    @Test
    fun missingOrUnknownVersionReturnsNull() {
        assertNull(StateSnapshot.decode(emptyMap(), commaFormat, base()))
        assertNull(
            StateSnapshot.decode(
                mapOf(StateSnapshot.KEY_VERSION to "2", StateSnapshot.KEY_EXPRESSION to "1+1"),
                commaFormat,
                base(),
            ),
        )
        assertNull(
            StateSnapshot.decode(
                mapOf(StateSnapshot.KEY_EXPRESSION to "1+1"),
                commaFormat,
                base(),
            ),
        )
    }

    @Test
    fun malformedValuesFallBackToBaseDefaults() {
        val saved = mapOf(
            StateSnapshot.KEY_VERSION to StateSnapshot.VERSION,
            StateSnapshot.KEY_EXPRESSION to "1".repeat(121),
            StateSnapshot.KEY_MODE to "BOGUS",
            StateSnapshot.KEY_PRE_EQUALS to "2".repeat(121),
            StateSnapshot.KEY_PREVIEW to "",
            StateSnapshot.KEY_RESULT to "9".repeat(200),
            StateSnapshot.KEY_ERROR to "NOT_AN_ERROR",
            StateSnapshot.KEY_ANGLE to "GRAD",
            StateSnapshot.KEY_SCIENTIFIC to "yes",
            StateSnapshot.KEY_INVERSE to "1",
            StateSnapshot.KEY_ANS to "not-a-number",
            StateSnapshot.KEY_MEMORY to "1,5",
            StateSnapshot.KEY_HISTORY to "{broken",
            StateSnapshot.KEY_COMMITTED to "3".repeat(300),
            StateSnapshot.KEY_CURRENT_RAW to "NaN",
        )
        val reference = base()
        val decoded = StateSnapshot.decode(saved, commaFormat, reference)
        assertNotNull(decoded)
        assertEquals(reference, decoded!!)
    }

    @Test
    fun malformedIndividualFieldsKeepValidOnes() {
        val saved = mapOf(
            StateSnapshot.KEY_VERSION to StateSnapshot.VERSION,
            StateSnapshot.KEY_EXPRESSION to "12+",
            StateSnapshot.KEY_MODE to "EDITING",
            StateSnapshot.KEY_PREVIEW to "oops",
            StateSnapshot.KEY_ANGLE to "RAD",
            StateSnapshot.KEY_SCIENTIFIC to "true",
            StateSnapshot.KEY_INVERSE to "nope",
            StateSnapshot.KEY_ANS to "",
            StateSnapshot.KEY_MEMORY to "5",
            StateSnapshot.KEY_HISTORY to "[]",
            StateSnapshot.KEY_CURRENT_RAW to "1.5E-12",
        )
        val reference = base(
            history = listOf(
                HistoryEntry("1+1", "2", "2", 1L),
            ),
        ).copy(ansValue = "42", memoryValue = "7", inverse = true)
        val decoded = StateSnapshot.decode(saved, commaFormat, reference)
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(InputState(expression = "12+", mode = InputMode.EDITING), restored.input)
        // A valid raw value re-renders the preview and discards the junk text.
        assertEquals("1,5E-12", restored.preview)
        assertNull(restored.resultText)
        assertNull(restored.error)
        assertEquals(AngleUnit.RAD, restored.angleUnit)
        assertTrue(restored.scientific)
        // Malformed inverse keeps the base value; empty ANS is a valid cleared value.
        assertTrue(restored.inverse)
        assertEquals("", restored.ansValue)
        assertEquals("5", restored.memoryValue)
        assertTrue(restored.history.isEmpty())
        assertNotNull(restored.currentRaw)
        assertEquals(0, BigDecimal("1.5E-12").compareTo(restored.currentRaw))
        assertNull(restored.committedExpression)
    }

    @Test
    fun preEqualsExpressionSurvivesResultRestore() {
        val state = resultState()
        val preEquals = state.input.preEqualsExpression
        assertNotNull(preEquals)
        val decoded = StateSnapshot.decode(
            StateSnapshot.encode(state),
            commaFormat,
            base(),
        )
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(preEquals, restored.input.preEqualsExpression)
        assertEquals(state.committedExpression, restored.committedExpression)
    }

    @Test
    fun absentOptionalKeysDecodeToNullsWithoutFailing() {
        val saved = mapOf(
            StateSnapshot.KEY_VERSION to StateSnapshot.VERSION,
            StateSnapshot.KEY_EXPRESSION to "",
            StateSnapshot.KEY_MODE to "EDITING",
        )
        val decoded = StateSnapshot.decode(saved, commaFormat, base())
        assertNotNull(decoded)
        val restored = decoded!!
        assertEquals(InputState(), restored.input)
        assertNull(restored.preview)
        assertNull(restored.resultText)
        assertNull(restored.error)
        assertNull(restored.committedExpression)
        assertNull(restored.currentRaw)
        assertEquals(commaFormat, restored.format)
        assertEquals("", restored.ansValue)
        assertEquals("0", restored.memoryValue)
    }

    @Test
    fun savedStateKeysAreUniqueAndPrefixed() {
        val handleKeys = StateSnapshot.fieldKeys.map { StateSnapshot.savedStateKey(it) }
        assertEquals(handleKeys.size, handleKeys.toSet().size)
        assertTrue(handleKeys.all { it.startsWith("calc_state.") })
        val encoded = StateSnapshot.encode(resultState())
        assertTrue(encoded.keys.all { it in StateSnapshot.fieldKeys })
        assertEquals(
            StateSnapshot.fieldKeys.toSet() -
                setOf(StateSnapshot.KEY_PREVIEW, StateSnapshot.KEY_ERROR),
            encoded.keys,
        )
    }
}
