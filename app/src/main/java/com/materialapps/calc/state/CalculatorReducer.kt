package com.materialapps.calc.state

import com.materialapps.calc.data.AppSettings
import com.materialapps.calc.data.HistoryEntry
import com.materialapps.calc.data.HistoryStore
import com.materialapps.calc.data.MemoryMath
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.CalcError
import com.materialapps.calc.engine.EvalResult
import com.materialapps.calc.engine.Evaluator
import com.materialapps.calc.engine.InputAction
import com.materialapps.calc.engine.InputController
import com.materialapps.calc.engine.InputMode
import com.materialapps.calc.engine.NumberFormatConfig
import com.materialapps.calc.engine.NumberFormatter
import com.materialapps.calc.engine.ParseResult
import com.materialapps.calc.engine.Parser
import java.math.BigDecimal

/**
 * Pure state transitions for the calculator (spec §5–§9). No Android
 * dependencies; every function returns a new [CalculatorUiState].
 */
object CalculatorReducer {

    /** Canonical typed bare number literal: optional `−`, digits, fraction, exponent. */
    private val BARE_NUMBER = Regex("^−?\\d+(\\.\\d*)?(E[+-]?\\d+)?$")

    private sealed interface EvalOutcome {
        data class Success(val value: BigDecimal) : EvalOutcome
        data class Failure(val error: CalcError) : EvalOutcome
    }

    fun initialState(
        settings: AppSettings,
        format: NumberFormatConfig,
        history: List<HistoryEntry> = emptyList(),
    ): CalculatorUiState = CalculatorUiState(
        angleUnit = settings.angleUnit,
        format = format,
        scientific = settings.scientificDefault,
        inverse = false,
        hapticsEnabled = settings.haptics,
        ansValue = settings.ansValue,
        memoryValue = settings.memoryValue.ifEmpty { "0" },
        history = history.take(HistoryStore.MAX_ENTRIES),
    )

    fun onAction(state: CalculatorUiState, action: InputAction): CalculatorUiState {
        val cleared = if (state.error == null) state else state.copy(error = null)
        val newInput = InputController.apply(cleared.input, action, hasAns = cleared.hasAns)
        if (newInput.mode == InputMode.RESULT) {
            // RESULT mode is only returned by InputController when the action
            // was ignored: keep the committed result and expression.
            return cleared
        }
        val raw = previewValue(newInput.expression, cleared.angleUnit, cleared.ansValue)
        return cleared.copy(
            input = newInput,
            preview = raw?.let { NumberFormatter.format(it, cleared.format) },
            resultText = null,
            committedExpression = null,
            currentRaw = raw,
        )
    }

    fun onEquals(state: CalculatorUiState, nowMillis: Long): CalculatorUiState {
        if (state.input.mode == InputMode.RESULT) return onEqualsInResult(state)

        val original = state.input.expression
        val closed = InputController.autoClose(original)
        return when (val outcome = evaluateOutcome(closed, state.angleUnit, state.ansValue)) {
            is EvalOutcome.Success -> commit(state, original, closed, outcome.value, nowMillis)
            is EvalOutcome.Failure -> when (outcome.error) {
                CalcError.INCOMPLETE -> state.copy(error = null)
                else -> state.copy(
                    error = outcome.error,
                    resultText = null,
                    preview = null,
                    committedExpression = null,
                    input = state.input,
                    currentRaw = null,
                )
            }
        }
    }

    /** `=` again in RESULT mode: re-evaluates the displayed value as a bare number. */
    private fun onEqualsInResult(state: CalculatorUiState): CalculatorUiState {
        val outcome = evaluateOutcome(state.input.expression, state.angleUnit, state.ansValue)
        return when (outcome) {
            is EvalOutcome.Success -> state.copy(
                resultText = NumberFormatter.format(outcome.value, state.format),
                error = null,
                currentRaw = outcome.value,
            )
            is EvalOutcome.Failure -> state
        }
    }

    private fun commit(
        state: CalculatorUiState,
        originalExpression: String,
        closedExpression: String,
        raw: BigDecimal,
        nowMillis: Long,
    ): CalculatorUiState {
        val canonical = NumberFormatter.canonical(raw)
        val display = NumberFormatter.format(raw, state.format)
        val expressionDisplay =
            displayExpression(closedExpression, state.format.decimalSeparator)
        val history = if (isBareNumber(originalExpression)) {
            state.history
        } else {
            HistoryStore.add(
                state.history,
                HistoryEntry(
                    expression = expressionDisplay,
                    displayResult = display,
                    rawValue = canonical,
                    timestamp = nowMillis,
                ),
            )
        }
        return state.copy(
            input = InputController.resultState(
                originalExpression = originalExpression,
                canonicalResult = canonical,
            ),
            preview = null,
            resultText = display,
            error = null,
            ansValue = NumberFormatter.canonicalRaw(raw),
            history = history,
            committedExpression = closedExpression,
            currentRaw = raw,
        )
    }

    // ---- Angle unit, format, and display toggles ----

    private fun setAngleUnit(state: CalculatorUiState, unit: AngleUnit): CalculatorUiState {
        if (state.angleUnit == unit) return state
        return recompute(state.copy(angleUnit = unit))
    }

    fun toggleAngleUnit(state: CalculatorUiState): CalculatorUiState =
        setAngleUnit(
            state,
            if (state.angleUnit == AngleUnit.DEG) AngleUnit.RAD else AngleUnit.DEG,
        )

    fun toggleScientific(state: CalculatorUiState): CalculatorUiState =
        state.copy(scientific = !state.scientific)

    fun toggleInverse(state: CalculatorUiState): CalculatorUiState =
        state.copy(inverse = !state.inverse)

    fun applyFormat(
        state: CalculatorUiState,
        format: NumberFormatConfig,
        angleUnit: AngleUnit = state.angleUnit,
        hapticsEnabled: Boolean = state.hapticsEnabled,
    ): CalculatorUiState = recompute(
        state.copy(
            format = format,
            angleUnit = angleUnit,
            hapticsEnabled = hapticsEnabled,
        ),
    )

    /** Recomputes the live preview in EDITING mode or re-formats the result in RESULT mode. */
    private fun recompute(state: CalculatorUiState): CalculatorUiState =
        if (state.input.mode == InputMode.RESULT) {
            val raw = state.currentRaw
            if (raw == null) {
                state
            } else {
                state.copy(resultText = NumberFormatter.format(raw, state.format))
            }
        } else {
            val raw = previewValue(state.input.expression, state.angleUnit, state.ansValue)
            state.copy(
                preview = raw?.let { NumberFormatter.format(it, state.format) },
                currentRaw = raw,
            )
        }

    /** Expression line text for [state] using the active decimal separator. */
    fun displayExpression(state: CalculatorUiState): String {
        val decimalSeparator = state.format.decimalSeparator
        val source = if (state.input.mode == InputMode.RESULT) {
            state.committedExpression
                ?: state.input.preEqualsExpression
                ?: state.input.expression
        } else {
            state.input.expression
        }
        return displayExpression(source, decimalSeparator)
    }

    /** Maps canonical `.` decimal points to the active display separator. */
    fun displayExpression(canonical: String, decimalSeparator: Char): String =
        if (decimalSeparator == '.') canonical else canonical.replace('.', decimalSeparator)

    // ---- Memory (operates on the current raw value, spec §9) ----

    fun memoryStore(state: CalculatorUiState): CalculatorUiState {
        val raw = state.currentRaw ?: return state
        return state.copy(memoryValue = MemoryMath.store(raw))
    }

    fun memoryAdd(state: CalculatorUiState): CalculatorUiState {
        val raw = state.currentRaw ?: return state
        return state.copy(memoryValue = MemoryMath.add(state.memoryValue, raw))
    }

    fun memorySubtract(state: CalculatorUiState): CalculatorUiState {
        val raw = state.currentRaw ?: return state
        return state.copy(memoryValue = MemoryMath.subtract(state.memoryValue, raw))
    }

    fun memoryClear(state: CalculatorUiState): CalculatorUiState =
        state.copy(memoryValue = MemoryMath.clear())

    fun memoryRecall(state: CalculatorUiState): CalculatorUiState =
        onAction(state, InputAction.InsertValue(InputController.literal(state.memoryValue)))

    // ---- ANS (spec §9) ----

    /** Clears ANS (Settings › Data); expression, result, memory, and history stay intact. */
    fun clearAns(state: CalculatorUiState): CalculatorUiState =
        if (state.ansValue.isEmpty()) state else state.copy(ansValue = "")

    // ---- History (spec §8) ----

    fun historySelect(state: CalculatorUiState, entry: HistoryEntry): CalculatorUiState =
        onAction(state, InputAction.InsertValue(InputController.literal(entry.rawValue)))

    fun historyDelete(state: CalculatorUiState, index: Int): CalculatorUiState =
        state.copy(history = HistoryStore.removeAt(state.history, index))

    fun historyClear(state: CalculatorUiState): CalculatorUiState =
        state.copy(history = HistoryStore.clear())

    fun historyRestore(
        state: CalculatorUiState,
        entries: List<HistoryEntry>,
    ): CalculatorUiState = state.copy(history = HistoryStore.restore(entries))

    // ---- Evaluation helpers ----

    /** Live preview value: parsed without auto-closing; null on any failure. */
    private fun previewValue(
        expression: String,
        angleUnit: AngleUnit,
        ansValue: String,
    ): BigDecimal? {
        if (expression.isEmpty()) return null
        return when (val outcome = evaluateOutcome(expression, angleUnit, ansValue)) {
            is EvalOutcome.Success -> outcome.value
            is EvalOutcome.Failure -> null
        }
    }

    private fun evaluateOutcome(
        expression: String,
        angleUnit: AngleUnit,
        ansValue: String,
    ): EvalOutcome {
        val parsed = Parser.parse(expression)
        if (parsed is ParseResult.Failure) return EvalOutcome.Failure(parsed.error)
        val expr = (parsed as ParseResult.Success).expr
        val ans = ansValue.toBigDecimalOrNull()
        return when (val result = Evaluator.evaluate(expr, angleUnit, ans)) {
            is EvalResult.Success -> EvalOutcome.Success(result.value)
            is EvalResult.Failure -> EvalOutcome.Failure(result.error)
        }
    }

    private fun isBareNumber(expression: String): Boolean = BARE_NUMBER.matches(expression)
}
