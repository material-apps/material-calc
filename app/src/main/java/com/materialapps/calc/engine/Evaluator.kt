package com.materialapps.calc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Outcome of evaluating an [Expr]: a decimal value or an error kind. */
sealed interface EvalResult {
    data class Success(val value: BigDecimal) : EvalResult
    data class Failure(val error: CalcError) : EvalResult
}

/**
 * Evaluates a parsed expression per spec §3–§4.
 *
 * Decimal arithmetic (`+ − × ÷`, plain `%`, integer `^`, factorial, negation)
 * uses [MC] (34 significant digits, half-even). Functions, `cbrt`, and other
 * powers go through [Double] and convert back via the shortest decimal
 * representation. Evaluation is strict: the first failure (left operand, then
 * right operand, then operation) propagates. Never throws.
 */
class Evaluator(
    private val angleUnit: AngleUnit = AngleUnit.DEG,
    private val ans: BigDecimal? = null,
) {

    fun evaluate(expr: Expr): EvalResult = when (val result = eval(expr)) {
        is EvalResult.Failure -> result
        is EvalResult.Success -> finish(result.value)
    }

    private fun eval(expr: Expr): EvalResult = when (expr) {
        is Number -> EvalResult.Success(expr.value)
        is Const -> evalConst(expr.kind)
        is UnaryMinus -> evalUnaryMinus(expr)
        is Binary -> evalBinary(expr)
        is Percent -> plainPercent(expr)
        is Factorial -> evalFactorial(expr)
        is FunctionCall -> evalFunction(expr)
    }

    private fun evalConst(kind: ConstKind): EvalResult = when (kind) {
        ConstKind.PI -> EvalResult.Success(PI)
        ConstKind.E -> EvalResult.Success(E)
        ConstKind.ANS -> ans?.let { finish(it) } ?: EvalResult.Failure(CalcError.INCOMPLETE)
    }

    private fun evalUnaryMinus(expr: UnaryMinus): EvalResult =
        when (val operand = eval(expr.operand)) {
            is EvalResult.Failure -> operand
            is EvalResult.Success -> finish(operand.value.negate(MC))
        }

    private fun evalBinary(expr: Binary): EvalResult = when (expr.op) {
        BinOp.ADD, BinOp.SUB -> addOrSubtract(expr)
        BinOp.MUL -> binary(expr) { a, b -> finish(a.multiply(b, MC)) }
        BinOp.DIV -> binary(expr) { a, b ->
            if (b.signum() == 0) {
                EvalResult.Failure(CalcError.DIVISION_BY_ZERO)
            } else {
                finish(a.divide(b, MC))
            }
        }
        BinOp.POW -> power(expr)
    }

    private inline fun binary(
        expr: Binary,
        op: (BigDecimal, BigDecimal) -> EvalResult,
    ): EvalResult = when (val left = eval(expr.left)) {
        is EvalResult.Failure -> left
        is EvalResult.Success -> when (val right = eval(expr.right)) {
            is EvalResult.Failure -> right
            is EvalResult.Success -> op(left.value, right.value)
        }
    }

    private fun addOrSubtract(expr: Binary): EvalResult =
        when (val left = eval(expr.left)) {
            is EvalResult.Failure -> left
            is EvalResult.Success -> {
                val rightExpr = expr.right
                if (rightExpr is Percent) {
                    // Additive percent (spec §3): A ± A·B/100.
                    when (val b = eval(rightExpr.operand)) {
                        is EvalResult.Failure -> b
                        is EvalResult.Success -> {
                            val contribution =
                                left.value.multiply(b.value, MC).divide(HUNDRED, MC)
                            val value = if (expr.op == BinOp.ADD) {
                                left.value.add(contribution, MC)
                            } else {
                                left.value.subtract(contribution, MC)
                            }
                            finish(value)
                        }
                    }
                } else {
                    when (val right = eval(rightExpr)) {
                        is EvalResult.Failure -> right
                        is EvalResult.Success -> {
                            val value = if (expr.op == BinOp.ADD) {
                                left.value.add(right.value, MC)
                            } else {
                                left.value.subtract(right.value, MC)
                            }
                            finish(value)
                        }
                    }
                }
            }
        }

    /** Any position other than the direct right operand of `+`/`−`. */
    private fun plainPercent(expr: Percent): EvalResult =
        when (val operand = eval(expr.operand)) {
            is EvalResult.Failure -> operand
            is EvalResult.Success -> finish(operand.value.divide(HUNDRED, MC))
        }

    private fun power(expr: Binary): EvalResult =
        when (val base = eval(expr.left)) {
            is EvalResult.Failure -> base
            is EvalResult.Success -> when (val exponent = eval(expr.right)) {
                is EvalResult.Failure -> exponent
                is EvalResult.Success -> powerOf(base.value, exponent.value)
            }
        }

    private fun powerOf(base: BigDecimal, exp: BigDecimal): EvalResult {
        if (base.signum() == 0) {
            return when (exp.signum()) {
                -1 -> EvalResult.Failure(CalcError.DIVISION_BY_ZERO)
                0 -> EvalResult.Success(BigDecimal.ONE)
                else -> EvalResult.Success(BigDecimal.ZERO)
            }
        }
        val isInteger = exp.stripTrailingZeros().scale() <= 0
        if (!isInteger && base.signum() < 0) {
            return EvalResult.Failure(CalcError.DOMAIN)
        }
        if (isInteger && exp.abs().compareTo(MAX_DECIMAL_EXPONENT) <= 0) {
            // The guard above keeps |exp| <= 9999, so toBigIntegerExact is safe.
            val n = exp.toBigIntegerExact().toInt()
            if (n == 0) return EvalResult.Success(BigDecimal.ONE)
            val magnitude = base.abs()
            // The result grows when |base| > 1 with n > 0 or |base| < 1 with n < 0.
            val grows = (n > 0 && magnitude > BigDecimal.ONE) ||
                (n < 0 && magnitude < BigDecimal.ONE)
            if (grows) {
                val d = magnitude.toDouble()
                val estimate = if (d.isFinite() && d > 0.0) {
                    Math.log10(d) * n
                } else {
                    // Outside Double range: decimal exponent ≈ floor(log10) + 1.
                    (magnitude.precision() - magnitude.scale()).toDouble() * n
                }
                if (estimate > POWER_ESTIMATE_LIMIT) {
                    return EvalResult.Failure(CalcError.OVERFLOW)
                }
            }
            return try {
                if (n > 0) {
                    finish(base.pow(n, MC))
                } else {
                    finish(BigDecimal.ONE.divide(base.pow(-n, MC), MC))
                }
            } catch (e: ArithmeticException) {
                // Extreme scales overflow BigDecimal's int scale in the growing
                // direction and underflow to zero in the shrinking direction.
                if (grows) {
                    EvalResult.Failure(CalcError.OVERFLOW)
                } else {
                    EvalResult.Success(BigDecimal.ZERO)
                }
            }
        }
        return fromDouble(Math.pow(base.toDouble(), exp.toDouble()))
    }

    private fun evalFactorial(expr: Factorial): EvalResult =
        when (val operand = eval(expr.operand)) {
            is EvalResult.Failure -> operand
            is EvalResult.Success -> factorialOf(operand.value)
        }

    private fun factorialOf(value: BigDecimal): EvalResult {
        val integerValued = value.stripTrailingZeros().scale() <= 0
        if (!integerValued || value.signum() < 0) {
            return EvalResult.Failure(CalcError.DOMAIN)
        }
        if (value.compareTo(MAX_FACTORIAL_ARG) > 0) {
            return EvalResult.Failure(CalcError.OVERFLOW)
        }
        val n = value.toBigIntegerExact().toInt()
        var acc = BigDecimal.ONE
        for (i in 2..n) acc = acc.multiply(BigDecimal.valueOf(i.toLong()), MC)
        return finish(acc)
    }

    private fun evalFunction(call: FunctionCall): EvalResult =
        when (val operand = eval(call.operand)) {
            is EvalResult.Failure -> operand
            is EvalResult.Success -> applyFunction(call.fn, operand.value)
        }

    private fun applyFunction(fn: Fn, x: BigDecimal): EvalResult = when (fn) {
        Fn.SIN -> fromDouble(sin(toRadians(x)))
        Fn.COS -> fromDouble(cos(toRadians(x)))
        Fn.TAN -> if (angleUnit == AngleUnit.DEG && tanUndefinedInDegrees(x)) {
            EvalResult.Failure(CalcError.DOMAIN)
        } else {
            fromDouble(tan(toRadians(x)))
        }
        Fn.ASIN -> if (x.abs().compareTo(BigDecimal.ONE) > 0) {
            EvalResult.Failure(CalcError.DOMAIN)
        } else {
            fromDouble(fromRadians(asin(x.toDouble())))
        }
        Fn.ACOS -> if (x.abs().compareTo(BigDecimal.ONE) > 0) {
            EvalResult.Failure(CalcError.DOMAIN)
        } else {
            fromDouble(fromRadians(acos(x.toDouble())))
        }
        Fn.ATAN -> fromDouble(fromRadians(atan(x.toDouble())))
        Fn.LN -> if (x.signum() <= 0) {
            EvalResult.Failure(CalcError.DOMAIN)
        } else {
            fromDouble(ln(x.toDouble()))
        }
        Fn.LOG -> if (x.signum() <= 0) {
            EvalResult.Failure(CalcError.DOMAIN)
        } else {
            fromDouble(log10(x.toDouble()))
        }
        Fn.SQRT -> sqrtOf(x)
        Fn.CBRT -> fromDouble(cbrt(x.toDouble()))
    }

    private fun toRadians(x: BigDecimal): Double =
        if (angleUnit == AngleUnit.DEG) Math.toRadians(x.toDouble()) else x.toDouble()

    private fun fromRadians(radians: Double): Double =
        if (angleUnit == AngleUnit.DEG) Math.toDegrees(radians) else radians

    /**
     * Exact decimal check: x normalized modulo 180 equals 90
     * (covers 90, 270, −90, 450, …).
     */
    private fun tanUndefinedInDegrees(x: BigDecimal): Boolean {
        var r = x.remainder(ONE_EIGHTY)
        if (r.signum() < 0) r = r.add(ONE_EIGHTY)
        return r.compareTo(NINETY) == 0
    }

    private fun sqrtOf(x: BigDecimal): EvalResult {
        if (x.signum() < 0) return EvalResult.Failure(CalcError.DOMAIN)
        if (x.signum() == 0) return EvalResult.Success(BigDecimal.ZERO)
        var y = sqrtGuess(x)
        repeat(NEWTON_ITERATIONS) {
            val next = y.add(x.divide(y, SQRT_MC), SQRT_MC).divide(TWO, SQRT_MC)
            if (next.compareTo(y) == 0) return finish(next.round(MC))
            y = next
        }
        return finish(y.round(MC))
    }

    private fun sqrtGuess(x: BigDecimal): BigDecimal {
        val d = x.toDouble()
        if (d.isFinite() && d > 0.0) {
            val s = sqrt(d)
            if (s.isFinite() && s > 0.0) return BigDecimal(s.toString())
        }
        // Outside Double range: 10^(floor(decimalExponent / 2)).
        val exp = x.precision().toLong() - x.scale().toLong() - 1L
        val half = Math.floorDiv(exp, 2L).toInt()
        return BigDecimal.ONE.scaleByPowerOfTen(half)
    }

    /** Double result → BigDecimal via shortest decimal string; checks NaN/overflow. */
    private fun fromDouble(d: Double): EvalResult {
        if (d.isNaN()) return EvalResult.Failure(CalcError.DOMAIN)
        if (d.isInfinite()) return EvalResult.Failure(CalcError.OVERFLOW)
        val value = if (d == 0.0) BigDecimal.ZERO else BigDecimal(d.toString())
        return finish(value)
    }

    /** Normalizes zero to [BigDecimal.ZERO] and enforces the overflow bound. */
    private fun finish(value: BigDecimal): EvalResult {
        if (value.signum() == 0) return EvalResult.Success(BigDecimal.ZERO)
        if (exceedsLimit(value)) return EvalResult.Failure(CalcError.OVERFLOW)
        return EvalResult.Success(value)
    }

    /** True when |value| > 1e1000 (strictly). */
    private fun exceedsLimit(value: BigDecimal): Boolean {
        val exp = value.precision().toLong() - value.scale().toLong() - 1L
        if (exp != LIMIT_EXPONENT) return exp > LIMIT_EXPONENT
        return value.abs().compareTo(LIMIT) > 0
    }

    companion object {
        private val MC = MathContext(34, RoundingMode.HALF_EVEN)
        // Guard precision for Newton sqrt so the final 34-digit rounding is exact.
        private val SQRT_MC = MathContext(40, RoundingMode.HALF_EVEN)
        private val PI = BigDecimal("3.141592653589793238462643383279503")
        private val E = BigDecimal("2.718281828459045235360287471352662")

        private val TWO = BigDecimal.valueOf(2)
        private val NINETY = BigDecimal.valueOf(90)
        private val HUNDRED = BigDecimal.valueOf(100)
        private val ONE_EIGHTY = BigDecimal.valueOf(180)
        private val MAX_DECIMAL_EXPONENT = BigDecimal.valueOf(9999)
        private val MAX_FACTORIAL_ARG = BigDecimal.valueOf(170)
        private val LIMIT = BigDecimal("1e1000")
        private const val LIMIT_EXPONENT = 1000L
        private const val NEWTON_ITERATIONS = 10
        private const val POWER_ESTIMATE_LIMIT = 1035.0

        fun evaluate(
            expr: Expr,
            angleUnit: AngleUnit = AngleUnit.DEG,
            ans: BigDecimal? = null,
        ): EvalResult = Evaluator(angleUnit, ans).evaluate(expr)
    }
}
