package com.materialapps.calc.engine

import java.math.BigDecimal
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Randomized parser/evaluator safety suites (spec §2–§4).
 *
 * Exercises the full lexical alphabet (canonical operators, functions, roots,
 * constants, ASCII lookalikes, unicode junk, whitespace) and a random valid
 * expression grammar. The parser and evaluator are total functions: they must
 * never throw, and every successful value stays within the |x| ≤ 1e1000 bound.
 */
class ParserFuzzTest {

    private val limit = BigDecimal("1e1000")

    @Test
    fun randomTokenStreamsNeverThrowAndRespectBounds() {
        val tokens = listOf(
            "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", ".", ".",
            "+", "−", "×", "÷", "^", "(", ")", "%", "!", "π", "e", "ANS",
            "sin(", "cos(", "tan(", "asin(", "acos(", "atan(", "ln(", "log(", "√(", "∛(",
            "-", "*", "/", "E",
            "∑", "中文", "😀", " ", "\n", "\t", "\r", "a", "x", "s", "i", "n",
        )
        val random = Random(20261224)
        repeat(2200) { case ->
            val targetLength = random.nextInt(0, 61)
            val builder = StringBuilder(targetLength)
            while (builder.length < targetLength) {
                val token = tokens[random.nextInt(tokens.size)]
                val remaining = targetLength - builder.length
                if (token.length <= remaining) {
                    builder.append(token)
                } else {
                    builder.append(token, 0, remaining)
                }
            }
            val input = builder.toString()
            val parsed = Parser.parse(input)
            when (parsed) {
                is ParseResult.Failure -> assertTrue(
                    "case $case <$input>: unexpected error ${parsed.error}",
                    parsed.error == CalcError.INCOMPLETE || parsed.error == CalcError.SYNTAX,
                )

                is ParseResult.Success -> {
                    val evaluated = Evaluator.evaluate(
                        parsed.expr,
                        AngleUnit.DEG,
                        BigDecimal("2.5"),
                    )
                    when (evaluated) {
                        is EvalResult.Success -> assertTrue(
                            "case $case <$input>: out-of-bound result ${evaluated.value}",
                            evaluated.value.abs() <= limit,
                        )

                        is EvalResult.Failure -> assertTrue(
                            "case $case <$input>: unexpected error ${evaluated.error}",
                            evaluated.error in CalcError.values(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun randomTemplateExpressionsNeverThrowAndRespectBounds() {
        val random = Random(20261225)
        val atoms = listOf(
            "0", "1", "2", "3", "4", "5", "7", "9", "10", "0.5", "1.5", "2.25",
            "π", "e", "ANS",
        )
        val operators = listOf("+", "−", "×", "÷")
        val functions = listOf("sin", "cos", "tan", "asin", "acos", "atan", "ln", "log", "√", "∛")
        val postfixes = listOf("!", "%", "!!", "%%")

        fun generate(depth: Int): String {
            if (depth <= 0) return atoms[random.nextInt(atoms.size)]
            return when (random.nextInt(12)) {
                0 -> "(${generate(depth - 1)})"
                1 -> "−(${generate(depth - 1)})"
                2 -> "(${generate(depth - 1)})${operators[random.nextInt(operators.size)]}" +
                    "(${generate(depth - 1)})"
                3 -> "(${generate(depth - 1)})^(${random.nextInt(0, 10)})"
                4 -> "(${generate(depth - 1)})^(−${random.nextInt(1, 6)})"
                5 -> "${functions[random.nextInt(functions.size)]}(${generate(depth - 1)})"
                6 -> "(${generate(depth - 1)})${postfixes[random.nextInt(postfixes.size)]}"
                7 -> "(−${atoms[random.nextInt(atoms.size)]})"
                8 -> "(${generate(depth - 1)})×(${generate(depth - 1)})"
                9 -> "(${generate(depth - 1)})%"
                10 -> "(${generate(depth - 1)})!"
                else -> atoms[random.nextInt(atoms.size)]
            }
        }

        repeat(320) { case ->
            val input = generate(3)
            val parsed = Parser.parse(input)
            assertTrue(
                "case $case <$input>: expected parse success but got $parsed",
                parsed is ParseResult.Success,
            )
            val evaluated = Evaluator.evaluate(
                (parsed as ParseResult.Success).expr,
                AngleUnit.DEG,
                BigDecimal("2.5"),
            )
            when (evaluated) {
                is EvalResult.Success -> assertTrue(
                    "case $case <$input>: out-of-bound result ${evaluated.value}",
                    evaluated.value.abs() <= limit,
                )

                is EvalResult.Failure -> assertTrue(
                    "case $case <$input>: unexpected error ${evaluated.error}",
                    evaluated.error in CalcError.values(),
                )
            }
        }
    }
}
