package com.materialapps.calc.engine

/**
 * Engine error kinds (spec §4).
 *
 * Parsing produces only [INCOMPLETE] and [SYNTAX]; the remaining kinds are
 * reserved for evaluation.
 */
enum class CalcError {
    INCOMPLETE,
    SYNTAX,
    DIVISION_BY_ZERO,
    DOMAIN,
    OVERFLOW,
}

/** Angle unit used by trigonometric evaluation (spec §4). */
enum class AngleUnit { DEG, RAD }
