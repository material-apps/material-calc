package com.materialapps.calc.engine

import java.math.BigDecimal

/** Token produced by [Lexer]; canonical operator characters only (spec §2). */
internal sealed interface Token {
    data class Num(val value: BigDecimal) : Token
    data class Const(val kind: ConstKind) : Token
    data class Function(val fn: Fn) : Token
    data object Plus : Token
    data object Minus : Token
    data object Times : Token
    data object Divide : Token
    data object Power : Token
    data object LParen : Token
    data object RParen : Token
    data object Percent : Token
    data object Factorial : Token
}

/** Outcome of tokenizing: a token stream or a lexical [CalcError.SYNTAX]. */
internal sealed interface LexResult {
    data class Success(val tokens: List<Token>) : LexResult
    data class Failure(val error: CalcError) : LexResult
}

/**
 * Tokenizer implementing the lexical rules of spec §2.
 *
 * Whitespace is ignored. Only canonical operator characters are accepted:
 * `−` (U+2212), `×` (U+00D7), `÷` (U+00F7); ASCII `-`, `*`, `/` are errors
 * outside number exponents.
 */
internal object Lexer {

    private val functions = listOf(
        "asin" to Fn.ASIN,
        "acos" to Fn.ACOS,
        "atan" to Fn.ATAN,
        "sin" to Fn.SIN,
        "cos" to Fn.COS,
        "tan" to Fn.TAN,
        "ln" to Fn.LN,
        "log" to Fn.LOG,
    )

    fun tokenize(input: String): LexResult {
        val tokens = ArrayList<Token>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c.isWhitespace()) {
                i++
                continue
            }
            if (c in '0'..'9' || (c == '.' && i + 1 < input.length && input[i + 1] in '0'..'9')) {
                val end = numberEnd(input, i)
                val raw = input.substring(i, end)
                if (!exponentWithinLimit(raw)) {
                    return LexResult.Failure(CalcError.SYNTAX)
                }
                val value = try {
                    BigDecimal(normalizeNumber(raw))
                } catch (e: NumberFormatException) {
                    // Exponent outside BigDecimal's integer range.
                    return LexResult.Failure(CalcError.SYNTAX)
                }
                tokens.add(Token.Num(value))
                i = end
                continue
            }
            when {
                c == 'π' -> {
                    tokens.add(Token.Const(ConstKind.PI))
                    i++
                }
                c == '√' -> {
                    tokens.add(Token.Function(Fn.SQRT))
                    i++
                }
                c == '∛' -> {
                    tokens.add(Token.Function(Fn.CBRT))
                    i++
                }
                c in 'A'..'Z' || c in 'a'..'z' -> {
                    val match = matchWord(input, i) ?: return LexResult.Failure(CalcError.SYNTAX)
                    tokens.add(match.first)
                    i += match.second
                }
                else -> {
                    val token = when (c) {
                        '+' -> Token.Plus
                        '−' -> Token.Minus
                        '×' -> Token.Times
                        '÷' -> Token.Divide
                        '^' -> Token.Power
                        '(' -> Token.LParen
                        ')' -> Token.RParen
                        '%' -> Token.Percent
                        '!' -> Token.Factorial
                        else -> return LexResult.Failure(CalcError.SYNTAX)
                    }
                    tokens.add(token)
                    i++
                }
            }
        }
        return LexResult.Success(tokens)
    }

    /**
     * Greedy prefix match of a constant or function name at [start].
     * Does not consume a maximal letter run: `esin(1)` lexes as `e`, `sin`, ...
     * and `sin30` as `sin`, `30`.
     */
    private fun matchWord(input: String, start: Int): Pair<Token, Int>? {
        if (input.startsWith("ANS", start)) return Token.Const(ConstKind.ANS) to 3
        for ((name, fn) in functions) {
            if (input.startsWith(name, start)) return Token.Function(fn) to name.length
        }
        if (input.startsWith("e", start)) return Token.Const(ConstKind.E) to 1
        return null
    }

    /** Returns the exclusive end of the number literal starting at [start]. */
    private fun numberEnd(input: String, start: Int): Int {
        var i = start
        val n = input.length
        if (input[i] == '.') {
            i++
            while (i < n && input[i] in '0'..'9') i++
        } else {
            while (i < n && input[i] in '0'..'9') i++
            if (i < n && input[i] == '.') {
                i++
                while (i < n && input[i] in '0'..'9') i++
            }
        }
        // `e`/`E` starts an exponent only before an optional ASCII sign and at
        // least one digit; otherwise the letter is left for word matching.
        if (i < n && (input[i] == 'e' || input[i] == 'E')) {
            var j = i + 1
            if (j < n && (input[j] == '+' || input[j] == '-')) j++
            if (j < n && input[j] in '0'..'9') {
                while (j < n && input[j] in '0'..'9') j++
                i = j
            }
        }
        return i
    }

    /** Rewrites `5.` → `5` and `.5` → `0.5` so BigDecimal parses the exact literal. */
    private fun normalizeNumber(raw: String): String {
        val expIndex = raw.indexOfFirst { it == 'e' || it == 'E' }
        val mantissa = if (expIndex < 0) raw else raw.substring(0, expIndex)
        val exponent = if (expIndex < 0) "" else raw.substring(expIndex)
        var m = mantissa
        if (m.startsWith(".")) m = "0$m"
        if (m.endsWith(".")) m = m.dropLast(1)
        return m + exponent
    }

    /**
     * Rejects exponents whose absolute magnitude exceeds 999_999 (sign and
     * leading zeros ignored), keeping the accepted range well inside
     * BigDecimal's int exponent while leaving overflow detection to evaluation.
     */
    private fun exponentWithinLimit(raw: String): Boolean {
        val expIndex = raw.indexOfFirst { it == 'e' || it == 'E' }
        if (expIndex < 0) return true
        var digits = raw.substring(expIndex + 1)
        if (digits.startsWith("+") || digits.startsWith("-")) digits = digits.substring(1)
        return digits.dropWhile { it == '0' }.length <= MAX_EXPONENT_DIGITS
    }

    private const val MAX_EXPONENT_DIGITS = 6
}
