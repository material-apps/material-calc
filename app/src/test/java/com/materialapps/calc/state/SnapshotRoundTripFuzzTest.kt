package com.materialapps.calc.state

import com.materialapps.calc.data.AppSettings
import com.materialapps.calc.data.MAX_HISTORY_ENTRIES
import com.materialapps.calc.engine.AngleUnit
import com.materialapps.calc.engine.Fn
import com.materialapps.calc.engine.InputAction
import com.materialapps.calc.engine.InputMode
import com.materialapps.calc.engine.NumberFormatConfig
import com.materialapps.calc.engine.NumberFormatter
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Randomized round-trip fuzzing for [StateSnapshot] over reducer-produced
 * states (spec §6, §8–§10), plus malformed-map decode safety and a regression
 * check for canonical values with six-digit exponents.
 */
class SnapshotRoundTripFuzzTest {

    private val insertLiterals = listOf("5", "(−5)", "1.5E-12", "0")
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
            listOf(
                Fn.SIN,
                Fn.COS,
                Fn.TAN,
                Fn.ASIN,
                Fn.ACOS,
                Fn.ATAN,
                Fn.LN,
                Fn.LOG,
                Fn.SQRT,
                Fn.CBRT,
            ).map { InputAction.Fn(it) } +
            listOf(InputAction.Pi, InputAction.E, InputAction.Ans) +
            insertLiterals.map { InputAction.InsertValue(it) } +
            listOf(InputAction.Backspace, InputAction.Clear)

    private val formats = listOf(
        NumberFormatConfig(),
        NumberFormatConfig(decimalSeparator = ',', grouping = true, groupingSeparator = '.'),
        NumberFormatConfig(decimalSeparator = ',', grouping = false, groupingSeparator = ','),
        NumberFormatConfig(decimalSeparator = '.', grouping = false, groupingSeparator = ','),
    )
    private val ansValues = listOf(
        "",
        "0",
        "2.5",
        "-5",
        "1.5E-12",
        "-0.3333333333333333333333333333333333",
        "1E-123456",
    )
    private val memoryValues = listOf(
        "0",
        "5",
        "-2.5",
        "1234567.89",
        "1.5E-123456",
    )
    private val extremeTimes = listOf(
        Long.MIN_VALUE,
        Long.MAX_VALUE,
        -1L,
        0L,
        1L,
    )

    private fun randomTime(random: Random): Long =
        if (random.nextInt(4) == 0) {
            extremeTimes[random.nextInt(extremeTimes.size)]
        } else {
            random.nextLong()
        }

    private fun assertSnapshotRoundTrips(state: CalculatorUiState, format: NumberFormatConfig) {
        val encoded = StateSnapshot.encode(state)
        // format and hapticsEnabled come from the caller/base, not the snapshot.
        val base = CalculatorReducer.initialState(
            AppSettings(haptics = state.hapticsEnabled),
            format,
        )
        val decoded = StateSnapshot.decode(encoded, format, base)
        assertNotNull("decode returned null for $encoded", decoded)
        val restored = decoded!!
        assertEquals(state.copy(currentRaw = null), restored.copy(currentRaw = null))
        val originalRaw = state.currentRaw
        val restoredRaw = restored.currentRaw
        assertTrue("currentRaw presence mismatch", (originalRaw == null) == (restoredRaw == null))
        if (originalRaw != null && restoredRaw != null) {
            assertTrue(
                "currentRaw mismatch for <${state.input.expression}>",
                originalRaw.compareTo(restoredRaw) == 0,
            )
        }
    }

    @Test
    fun randomReducerStatesRoundTripThroughSnapshot() {
        val random = Random(20261229)
        repeat(100) { seq ->
            val format = formats[random.nextInt(formats.size)]
            val settings = AppSettings(
                scientificDefault = random.nextBoolean(),
                angleUnit = if (random.nextBoolean()) AngleUnit.DEG else AngleUnit.RAD,
                haptics = random.nextBoolean(),
                memoryValue = memoryValues[random.nextInt(memoryValues.size)],
                ansValue = ansValues[random.nextInt(ansValues.size)],
            )
            var state = CalculatorReducer.initialState(settings, format)
                .copy(inverse = random.nextBoolean())
            val steps = 1 + random.nextInt(35)
            repeat(steps) {
                state = if (random.nextInt(7) == 0) {
                    CalculatorReducer.onEquals(state, randomTime(random))
                } else {
                    val action = actionPool[random.nextInt(actionPool.size)]
                    CalculatorReducer.onAction(state, action)
                }
            }
            assertSnapshotRoundTrips(state, format)
        }
    }

    @Test
    fun canonicalSixDigitExponentRoundTrips() {
        val format = formats[0]
        var state = CalculatorReducer.initialState(
            AppSettings(ansValue = "1E-123456", memoryValue = "1.5E-123456"),
            format,
        )
        state = CalculatorReducer.onAction(state, InputAction.InsertValue("1.5E-12"))
        for (digit in listOf(3, 4, 5, 6)) {
            state = CalculatorReducer.onAction(state, InputAction.Digit(digit))
        }
        assertEquals("1.5E-123456", state.input.expression)
        assertNotNull(state.currentRaw)
        state = CalculatorReducer.onEquals(state, 123L)
        assertEquals(InputMode.RESULT, state.input.mode)
        assertEquals("1.5E-123456", state.ansValue)
        val raw = state.currentRaw
        assertNotNull(raw)
        assertEquals("1.5E-123456", NumberFormatter.canonicalRaw(raw!!))
        assertSnapshotRoundTrips(state, format)
    }

    @Test
    fun mutatedSnapshotsDecodeSafely() {
        val random = Random(20261230)
        val format = formats[0]
        val base = CalculatorReducer.initialState(AppSettings(), format)
        val states = (0 until 8).map {
            val settings = AppSettings(
                angleUnit = if (it % 2 == 0) AngleUnit.DEG else AngleUnit.RAD,
                memoryValue = memoryValues[it % memoryValues.size],
                ansValue = ansValues[it % ansValues.size],
            )
            var state = CalculatorReducer.initialState(settings, format)
            repeat(1 + random.nextInt(20)) {
                state = if (random.nextInt(7) == 0) {
                    CalculatorReducer.onEquals(state, randomTime(random))
                } else {
                    val action = actionPool[random.nextInt(actionPool.size)]
                    CalculatorReducer.onAction(state, action)
                }
            }
            state
        }
        val junkValues = listOf(
            "",
            "bogus",
            "true",
            "false",
            "1".repeat(121),
            "1".repeat(4096),
            "NaN",
            "1E+",
            "1E-123456",
            "-",
            "1.2.3",
            "null",
            "[]",
            "{}",
            "(".repeat(80) + "1" + ")".repeat(80),
            "−1",
            "1,5",
            "9223372036854775808",
            "1E" + "9".repeat(5000),
        )

        fun randomJunk(): String {
            val length = random.nextInt(0, 40)
            return buildString {
                repeat(length) {
                    when (random.nextInt(5)) {
                        0 -> append(random.nextInt(0, 0x20).toChar())
                        1 -> append(random.nextInt(0x20, 0x7F).toChar())
                        2 -> {
                            val unicode = "−×÷π√∛中文😀"
                            append(unicode[random.nextInt(unicode.length)])
                        }

                        3 -> append(random.nextInt(0, 0x10000).toChar())
                        else -> append(random.nextInt(0, 10))
                    }
                }
            }
        }

        repeat(300) { case ->
            val original = StateSnapshot.encode(states[random.nextInt(states.size)])
            val mutated = LinkedHashMap(original)
            when (random.nextInt(5)) {
                0 -> {
                    val key = mutated.keys.elementAt(random.nextInt(mutated.size))
                    mutated.remove(key)
                }

                1 -> {
                    val key = mutated.keys.elementAt(random.nextInt(mutated.size))
                    mutated[key] = junkValues[random.nextInt(junkValues.size)]
                }

                2 -> {
                    val key = mutated.keys.elementAt(random.nextInt(mutated.size))
                    mutated[key] = randomJunk()
                }

                3 -> {
                    mutated[StateSnapshot.KEY_VERSION] =
                        junkValues[random.nextInt(junkValues.size)]
                }

                else -> {
                    mutated["extra_${random.nextInt(100)}"] = randomJunk()
                    val key = mutated.keys.elementAt(random.nextInt(mutated.size))
                    mutated[key] = randomJunk()
                }
            }

            val decoded = StateSnapshot.decode(mutated, format, base)
            if (mutated[StateSnapshot.KEY_VERSION] != StateSnapshot.VERSION) {
                assertNull("case $case: bad version should decode null", decoded)
            } else {
                assertNotNull("case $case: valid version should decode a state", decoded)
                val restored = decoded!!
                assertEquals(format, restored.format)
                assertTrue(
                    "case $case: expression too long",
                    restored.input.expression.length <= 120,
                )
                assertTrue(
                    "case $case: preEquals too long",
                    (restored.input.preEqualsExpression?.length ?: 0) <= 120,
                )
                assertTrue(
                    "case $case: history above cap",
                    restored.history.size <= MAX_HISTORY_ENTRIES,
                )
                val preview = restored.preview
                assertTrue("case $case: blank preview stored", preview == null || preview.isNotEmpty())
                val resultText = restored.resultText
                assertTrue(
                    "case $case: blank result stored",
                    resultText == null || resultText.isNotEmpty(),
                )
                val committed = restored.committedExpression
                assertTrue(
                    "case $case: committed expression too long",
                    committed == null || committed.length <= 256,
                )
                assertTrue("case $case: ANS too long", restored.ansValue.length <= 4096)
                assertTrue("case $case: memory too long", restored.memoryValue.length <= 4096)
            }
        }
    }
}
