package com.materialapps.calc.engine

import java.math.BigDecimal

/** Named constants resolved by the evaluator. */
enum class ConstKind { PI, E, ANS }

/** Binary operators. Precedence is encoded in the AST shape. */
enum class BinOp { ADD, SUB, MUL, DIV, POW }

/** Built-in functions; `√` maps to [SQRT] and `∛` maps to [CBRT]. */
enum class Fn { SIN, COS, TAN, ASIN, ACOS, ATAN, LN, LOG, SQRT, CBRT }

/** Expression AST node. All nodes are immutable and compare structurally. */
sealed interface Expr

/**
 * Number literal with its exact decimal value
 * (`5.` → 5, `.5` → 0.5, `1.5E-12` → 1.5E-12).
 */
data class Number(val value: BigDecimal) : Expr {
    // BigDecimal equality is scale-sensitive (2e3 != 2000), so compare by
    // numeric value; equal ASTs should not depend on literal spelling.
    override fun equals(other: Any?): Boolean =
        this === other || (other is Number && value.compareTo(other.value) == 0)

    override fun hashCode(): Int {
        val canonical =
            if (value.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else value.stripTrailingZeros()
        return canonical.hashCode()
    }
}

data class Const(val kind: ConstKind) : Expr

data class UnaryMinus(val operand: Expr) : Expr

data class Binary(val op: BinOp, val left: Expr, val right: Expr) : Expr

/** Postfix `%`; semantics are applied by the evaluator (spec §3). */
data class Percent(val operand: Expr) : Expr

/** Postfix `!`. */
data class Factorial(val operand: Expr) : Expr

/** Function or root call; parentheses are mandatory in the grammar. */
data class FunctionCall(val fn: Fn, val operand: Expr) : Expr
