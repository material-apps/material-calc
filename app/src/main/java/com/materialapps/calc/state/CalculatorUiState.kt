package com.materialapps.calc.state

import androidx.compose.runtime.Immutable
import com.materialapps.calc.data.HistoryEntry
import com.materialapps.calc.data.MemoryMath
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.CalcError
import com.materialapps.calc.engine.InputState
import com.materialapps.calc.engine.NumberFormatConfig
import java.math.BigDecimal

/**
 * Immutable snapshot of the calculator screen (spec §5–§9).
 *
 * [preview] is the formatted live preview (null = blank) and [currentRaw] is
 * the raw value backing it; in [com.materialapps.calc.engine.InputMode.RESULT]
 * [resultText] is the formatted committed result and [committedExpression] is
 * the canonical auto-closed expression shown on the expression line.
 *
 * Marked [Immutable] for Compose: every field is a value class, enum, immutable
 * [String]/[BigDecimal], or a history list that the reducer replaces rather than
 * mutates, so composables can skip recomposition when the state reference is unchanged.
 */
@Immutable
data class CalculatorUiState(
    val input: InputState = InputState(),
    val preview: String? = null,
    val resultText: String? = null,
    val error: CalcError? = null,
    val angleUnit: AngleUnit = AngleUnit.DEG,
    val format: NumberFormatConfig = NumberFormatConfig(),
    val scientific: Boolean = false,
    val inverse: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val ansValue: String = "",
    val memoryValue: String = "0",
    val history: List<HistoryEntry> = emptyList(),
    val committedExpression: String? = null,
    val currentRaw: BigDecimal? = null,
) {
    /** True when ANS is available (spec §9). */
    val hasAns: Boolean get() = ansValue.isNotEmpty()

    /** True when memory is non-zero (active Memory button, enabled Clear memory action). */
    val memoryActive: Boolean get() = MemoryMath.isZero(memoryValue).not()
}
