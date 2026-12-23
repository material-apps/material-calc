package com.materialapps.calc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Locale presentation settings for [NumberFormatter.format] (spec §5). */
data class NumberFormatConfig(
    val decimalSeparator: Char = '.',
    val grouping: Boolean = true,
    val groupingSeparator: Char = ',',
)

/**
 * Formats computed results per spec §5.
 *
 * All three entry points share the same plain/scientific decision and
 * trailing-zero stripping. [format] renders display text (12 significant
 * digits, grouping, locale separators, U+2212 minus); [canonical] renders the
 * rounded canonical value string (ASCII `.`/`-`, no grouping); [canonicalRaw]
 * renders the unrounded computed result in the same canonical shape.
 *
 * Formatting is driven by the unscaled digit string and decimal exponent, so
 * values with extreme positive or negative scales (e.g. `1E-9999`) never rely
 * on `BigDecimal.toString()`/`toPlainString()`, and no finite input throws.
 */
object NumberFormatter {

    private const val DISPLAY_MINUS = '\u2212'
    private const val ASCII_MINUS = '-'
    private const val NBSP = '\u00A0'
    private val ROUND_MC = MathContext(12, RoundingMode.HALF_EVEN)

    // |x| is printed plainly when 0 or 1e-9 <= |x| < 1e12, i.e. floor(log10 |x|) in [-9, 11].
    private const val PLAIN_MIN_EXPONENT = -9L
    private const val PLAIN_MAX_EXPONENT = 11L

    fun format(value: BigDecimal, config: NumberFormatConfig = NumberFormatConfig()): String =
        render(
            value = value,
            decimalSeparator = config.decimalSeparator,
            grouping = config.grouping,
            groupingSeparator = config.groupingSeparator,
            minusSign = DISPLAY_MINUS,
            round = true,
        )

    fun canonical(value: BigDecimal): String = render(
        value = value,
        decimalSeparator = '.',
        grouping = false,
        groupingSeparator = ',',
        minusSign = ASCII_MINUS,
        round = true,
    )

    fun canonicalRaw(value: BigDecimal): String = render(
        value = value,
        decimalSeparator = '.',
        grouping = false,
        groupingSeparator = ',',
        minusSign = ASCII_MINUS,
        round = false,
    )

    private fun render(
        value: BigDecimal,
        decimalSeparator: Char,
        grouping: Boolean,
        groupingSeparator: Char,
        minusSign: Char,
        round: Boolean,
    ): String {
        // Normalize ±0 (including 0E5, -0.0) before any other decision.
        if (value.signum() == 0) return "0"
        val effective = if (round) value.round(ROUND_MC) else value
        if (effective.signum() == 0) return "0"

        val negative = effective.signum() < 0
        val abs = effective.abs()
        val digits = abs.unscaledValue().toString()
        val exponent = digits.length.toLong() - 1L - abs.scale().toLong()

        val body = if (exponent in PLAIN_MIN_EXPONENT..PLAIN_MAX_EXPONENT) {
            plain(digits, exponent, decimalSeparator, grouping, groupingSeparator)
        } else {
            scientific(digits, exponent, decimalSeparator)
        }
        return if (negative) "$minusSign$body" else body
    }

    private fun plain(
        digits: String,
        exponent: Long,
        decimalSeparator: Char,
        grouping: Boolean,
        groupingSeparator: Char,
    ): String {
        // Plain range bounds exponent to [-9, 11], so intLen is tiny.
        val intLen = exponent + 1L
        val integer: String
        val fraction: String
        if (intLen <= 0L) {
            integer = "0"
            fraction = "0".repeat((-intLen).toInt()) + digits
        } else if (digits.length <= intLen.toInt()) {
            integer = digits + "0".repeat(intLen.toInt() - digits.length)
            fraction = ""
        } else {
            val split = intLen.toInt()
            integer = digits.substring(0, split)
            fraction = digits.substring(split)
        }
        val trimmedFraction = fraction.trimEnd('0')
        val groupedInteger = if (grouping && integer.length >= 5) {
            groupDigits(integer, groupingSeparator, decimalSeparator)
        } else {
            integer
        }
        return if (trimmedFraction.isEmpty()) {
            groupedInteger
        } else {
            "$groupedInteger$decimalSeparator$trimmedFraction"
        }
    }

    private fun groupDigits(integer: String, separator: Char, decimalSeparator: Char): String {
        val effectiveSeparator = if (separator == decimalSeparator) NBSP else separator
        val firstGroup = integer.length % 3
        val result = StringBuilder(integer.length + integer.length / 3)
        var index = 0
        if (firstGroup != 0) {
            result.append(integer, 0, firstGroup)
            index = firstGroup
        }
        while (index < integer.length) {
            if (result.isNotEmpty()) result.append(effectiveSeparator)
            result.append(integer, index, index + 3)
            index += 3
        }
        return result.toString()
    }

    private fun scientific(digits: String, exponent: Long, decimalSeparator: Char): String {
        val integer = digits.substring(0, 1)
        val fraction = digits.substring(1).trimEnd('0')
        val mantissa = if (fraction.isEmpty()) integer else "$integer$decimalSeparator$fraction"
        // Long.toString uses ASCII '-' for negative exponents, no '+', no leading zeros.
        return mantissa + "E" + exponent.toString()
    }
}
