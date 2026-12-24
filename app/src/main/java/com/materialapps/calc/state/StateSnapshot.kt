package com.materialapps.calc.state

import com.materialapps.calc.data.HistoryCodec
import com.materialapps.calc.data.Json
import com.materialapps.calc.data.JsonValue
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.CalcError
import com.materialapps.calc.engine.InputMode
import com.materialapps.calc.engine.InputState
import com.materialapps.calc.engine.NumberFormatConfig
import com.materialapps.calc.engine.NumberFormatter
import java.math.BigDecimal

/**
 * Pure encode/decode for the session bits saved across process death.
 *
 * All values are plain strings so they map directly onto SavedStateHandle
 * entries. The display [NumberFormatConfig] is never stored: the caller
 * re-derives it from preferences and locale after restore and passes it to
 * [decode], so locale/separator changes are honoured on the restored text.
 * Every field is validated on decode; missing or malformed values fall back
 * to [base] (defaults rebuilt from preferences) instead of throwing. History
 * JSON above [MAX_HISTORY_JSON_LENGTH] is omitted on encode so an imported
 * oversized history stays in preferences instead of the saved-state bundle.
 */
object StateSnapshot {

    const val VERSION = "1"

    const val KEY_VERSION = "v"
    const val KEY_EXPRESSION = "expression"
    const val KEY_MODE = "mode"
    const val KEY_PRE_EQUALS = "pre_equals"
    const val KEY_PREVIEW = "preview"
    const val KEY_RESULT = "result"
    const val KEY_ERROR = "error"
    const val KEY_ANGLE = "angle"
    const val KEY_SCIENTIFIC = "scientific"
    const val KEY_INVERSE = "inverse"
    const val KEY_ANS = "ans"
    const val KEY_MEMORY = "memory"
    const val KEY_HISTORY = "history"
    const val KEY_COMMITTED = "committed"
    const val KEY_CURRENT_RAW = "current_raw"

    /** Every field name, so the ViewModel can mirror the snapshot into SavedStateHandle. */
    val fieldKeys: List<String> = listOf(
        KEY_VERSION,
        KEY_EXPRESSION,
        KEY_MODE,
        KEY_PRE_EQUALS,
        KEY_PREVIEW,
        KEY_RESULT,
        KEY_ERROR,
        KEY_ANGLE,
        KEY_SCIENTIFIC,
        KEY_INVERSE,
        KEY_ANS,
        KEY_MEMORY,
        KEY_HISTORY,
        KEY_COMMITTED,
        KEY_CURRENT_RAW,
    )

    private const val SAVED_STATE_PREFIX = "calc_state."

    private const val MAX_EXPRESSION_LENGTH = 120
    private const val MAX_CLOSED_EXPRESSION_LENGTH = 256
    private const val MAX_DISPLAY_TEXT_LENGTH = 128
    private const val MAX_NUMBER_LENGTH = 4096

    /**
     * Character budget for the saved history JSON. Imported history entries are only bounded by
     * the 2 MiB backup cap, so an oversized history is left out of the snapshot (the ViewModel
     * still persists it in preferences, and decode falls back to [CalculatorUiState.history]
     * from [base]) instead of risking `TransactionTooLargeException` on save.
     */
    private const val MAX_HISTORY_JSON_LENGTH = 100_000

    /**
     * Canonical numeric shape produced by [NumberFormatter.canonical]/[NumberFormatter.canonicalRaw].
     * The exponent may have any digit count accepted by the lexer/evaluator (e.g. `1.5E-123456`),
     * so the full string must also parse as a [BigDecimal].
     */
    private val CANONICAL_NUMBER = Regex("^-?\\d+(?:\\.\\d+)?(?:E[+-]?\\d+)?$")

    /** SavedStateHandle key for one snapshot [field]. */
    fun savedStateKey(field: String): String = SAVED_STATE_PREFIX + field

    fun encode(state: CalculatorUiState): Map<String, String> = buildMap {
        put(KEY_VERSION, VERSION)
        put(KEY_EXPRESSION, state.input.expression)
        put(KEY_MODE, state.input.mode.name)
        state.input.preEqualsExpression?.let { put(KEY_PRE_EQUALS, it) }
        state.preview?.let { put(KEY_PREVIEW, it) }
        state.resultText?.let { put(KEY_RESULT, it) }
        state.error?.let { put(KEY_ERROR, it.name) }
        put(KEY_ANGLE, state.angleUnit.name)
        put(KEY_SCIENTIFIC, state.scientific.toString())
        put(KEY_INVERSE, state.inverse.toString())
        put(KEY_ANS, state.ansValue)
        put(KEY_MEMORY, state.memoryValue)
        val historyJson = HistoryCodec.encode(state.history)
        if (historyJson.length <= MAX_HISTORY_JSON_LENGTH) put(KEY_HISTORY, historyJson)
        state.committedExpression?.let { put(KEY_COMMITTED, it) }
        state.currentRaw?.let { put(KEY_CURRENT_RAW, NumberFormatter.canonicalRaw(it)) }
    }

    /**
     * Rebuilds the saved state on top of [base], or returns null when no
     * usable snapshot exists (missing/unknown version) so the caller keeps
     * [base] untouched.
     */
    fun decode(
        saved: Map<String, String>,
        format: NumberFormatConfig,
        base: CalculatorUiState,
    ): CalculatorUiState? {
        if (saved[KEY_VERSION] != VERSION) return null
        val input = decodeInput(saved, base.input)
        val angle = parseAngle(saved[KEY_ANGLE]) ?: base.angleUnit
        val scientific = parseBoolean(saved[KEY_SCIENTIFIC]) ?: base.scientific
        val inverse = parseBoolean(saved[KEY_INVERSE]) ?: base.inverse
        val ans = decodeAns(saved[KEY_ANS], base.ansValue)
        val memory = saved[KEY_MEMORY]?.takeIf(::isCanonicalNumber) ?: base.memoryValue
        val history = saved[KEY_HISTORY]?.let { raw ->
            (Json.parse(raw) as? JsonValue.JsonArray)?.let { HistoryCodec.decode(it) }
                ?: base.history
        } ?: base.history
        val currentRaw = saved[KEY_CURRENT_RAW]?.let(::parseCanonicalNumber)
        // Re-render the saved display strings with the freshly derived [format]
        // whenever the raw value is known, so a locale/separator change while
        // the process was dead is reflected instead of showing stale text.
        val preview = if (input.mode == InputMode.EDITING && currentRaw != null) {
            NumberFormatter.format(currentRaw, format)
        } else {
            saved[KEY_PREVIEW]?.takeIf(::isDisplayText)
        }
        val resultText = if (input.mode == InputMode.RESULT && currentRaw != null) {
            NumberFormatter.format(currentRaw, format)
        } else {
            saved[KEY_RESULT]?.takeIf(::isDisplayText)
        }
        return base.copy(
            input = input,
            preview = preview,
            resultText = resultText,
            error = parseError(saved[KEY_ERROR]),
            angleUnit = angle,
            format = format,
            scientific = scientific,
            inverse = inverse,
            ansValue = ans,
            memoryValue = memory,
            history = history,
            committedExpression = saved[KEY_COMMITTED]?.takeIf {
                it.length <= MAX_CLOSED_EXPRESSION_LENGTH
            },
            currentRaw = currentRaw,
        )
    }

    private fun decodeInput(saved: Map<String, String>, base: InputState): InputState {
        val expression = saved[KEY_EXPRESSION]
            ?.takeIf { it.length <= MAX_EXPRESSION_LENGTH }
            ?: return base
        val mode = parseMode(saved[KEY_MODE]) ?: base.mode
        val preEquals = saved[KEY_PRE_EQUALS]
            ?.takeIf { it.length <= MAX_EXPRESSION_LENGTH }
        return InputState(
            expression = expression,
            mode = mode,
            preEqualsExpression = preEquals,
        )
    }

    /** Absent → base; empty string is a valid cleared ANS; malformed → base. */
    private fun decodeAns(raw: String?, base: String): String = when {
        raw == null -> base
        raw.isEmpty() -> ""
        isCanonicalNumber(raw) -> raw
        else -> base
    }

    private fun parseMode(value: String?): InputMode? = when (value) {
        InputMode.EDITING.name -> InputMode.EDITING
        InputMode.RESULT.name -> InputMode.RESULT
        else -> null
    }

    private fun parseAngle(value: String?): AngleUnit? = when (value) {
        AngleUnit.DEG.name -> AngleUnit.DEG
        AngleUnit.RAD.name -> AngleUnit.RAD
        else -> null
    }

    private fun parseError(value: String?): CalcError? = when (value) {
        CalcError.INCOMPLETE.name -> CalcError.INCOMPLETE
        CalcError.SYNTAX.name -> CalcError.SYNTAX
        CalcError.DIVISION_BY_ZERO.name -> CalcError.DIVISION_BY_ZERO
        CalcError.DOMAIN.name -> CalcError.DOMAIN
        CalcError.OVERFLOW.name -> CalcError.OVERFLOW
        else -> null
    }

    private fun parseBoolean(value: String?): Boolean? = when (value) {
        "true" -> true
        "false" -> false
        else -> null
    }

    private fun isDisplayText(value: String): Boolean =
        value.isNotEmpty() && value.length <= MAX_DISPLAY_TEXT_LENGTH

    private fun isCanonicalNumber(value: String): Boolean =
        value.length <= MAX_NUMBER_LENGTH && CANONICAL_NUMBER.matches(value) &&
            value.toBigDecimalOrNull() != null

    private fun parseCanonicalNumber(value: String): BigDecimal? =
        if (isCanonicalNumber(value)) value.toBigDecimalOrNull() else null
}
