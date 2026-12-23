package com.materialapps.calc.data

import com.materialapps.calc.engine.NumberFormatter
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Memory value math (spec §9): memory is stored as a canonical value string;
 * M+/M− use 34-digit BigDecimal arithmetic against the raw computed value,
 * then re-render canonically.
 */
object MemoryMath {

    private val MC = MathContext(34, RoundingMode.HALF_EVEN)

    fun store(raw: BigDecimal): String = NumberFormatter.canonical(raw)

    fun add(memory: String, raw: BigDecimal): String =
        NumberFormatter.canonical(parseMemory(memory).add(raw, MC))

    fun subtract(memory: String, raw: BigDecimal): String =
        NumberFormatter.canonical(parseMemory(memory).subtract(raw, MC))

    fun isZero(memory: String): Boolean = parseMemory(memory).signum() == 0

    fun clear(): String = "0"

    private fun parseMemory(memory: String): BigDecimal =
        try {
            BigDecimal(memory)
        } catch (e: NumberFormatException) {
            BigDecimal.ZERO
        }
}
