package com.materialapps.calc.engine

/** Input mode of the calculator display (spec §6–§7). */
enum class InputMode { EDITING, RESULT }

/**
 * Immutable input state for the calculator expression line.
 *
 * [expression] contains canonical tokens only: `+ − × ÷ ^ ( ) % ! π`, ASCII
 * `.` decimals, and ASCII `-` only inside `E` exponents.
 * [preEqualsExpression] is the expression snapshot restored by Backspace in
 * [InputMode.RESULT]; it is `null` while editing a fresh expression.
 */
data class InputState(
    val expression: String = "",
    val mode: InputMode = InputMode.EDITING,
    val preEqualsExpression: String? = null,
)

/** Keypad/input action interpreted by [InputController.apply] (spec §7). */
sealed interface InputAction {
    /** Digit key; [digit] must be in `0..9`. */
    data class Digit(val digit: Int) : InputAction {
        init {
            require(digit in 0..9) { "digit must be 0..9" }
        }
    }

    /** Function or root key; [fn] is the engine [com.materialapps.calc.engine.Fn]. */
    data class Fn(val fn: com.materialapps.calc.engine.Fn) : InputAction

    /** Insert a canonical numeric literal (memory/history), e.g. `(−5)` or `1.5E-12`. */
    data class InsertValue(val literal: String) : InputAction

    data object Decimal : InputAction
    data object Add : InputAction
    data object Subtract : InputAction
    data object Multiply : InputAction
    data object Divide : InputAction
    data object Power : InputAction
    data object Percent : InputAction
    data object Factorial : InputAction
    data object LeftParen : InputAction
    data object RightParen : InputAction
    data object Square : InputAction
    data object Reciprocal : InputAction
    data object Pi : InputAction
    data object E : InputAction
    data object Ans : InputAction
    data object Backspace : InputAction
    data object Clear : InputAction
}

/**
 * Pure input state machine implementing spec §7.
 *
 * The expression is a flat token list serialized with canonical tokens; edits
 * only append at the end. Multi-character tokens (`asin(`, `sin(`, `√(`, `^2`,
 * `ANS`, …) are atomic for backspace and token classification, while number
 * literals (digits, optional `.`, optional `E[+-]?digits`) scan as one token.
 */
object InputController {

    private const val MAX_EXPRESSION_LENGTH = 120

    private val MULTI_CHAR_TOKENS = listOf(
        "asin(", "acos(", "atan(", "sin(", "cos(", "tan(", "log(", "ln(", "√(", "∛(", "ANS", "^2",
    )

    private val MULTI_CHAR_TOKENS_LONGEST_FIRST =
        MULTI_CHAR_TOKENS.sortedByDescending { it.length }

    fun apply(state: InputState, action: InputAction, hasAns: Boolean = true): InputState {
        val next = when (action) {
            is InputAction.Clear -> InputState()
            is InputAction.Backspace -> backspace(state)
            else -> applyEditingOrResult(state, action, hasAns)
        }
        if (action !is InputAction.Clear && action !is InputAction.Backspace &&
            next.expression.length > MAX_EXPRESSION_LENGTH
        ) {
            return state
        }
        return next
    }

    /**
     * Converts a canonical value string (from [NumberFormatter.canonical] /
     * [NumberFormatter.canonicalRaw]) into an expression literal: negative
     * values become `(−<abs>)` with U+2212; non-negative values are unchanged.
     * Exponent ASCII `-` inside numbers is preserved.
     */
    fun literal(canonicalValue: String): String {
        if (!canonicalValue.startsWith("-")) return canonicalValue
        val body = canonicalValue.substring(1)
        return if (isZeroBody(body)) "0" else "(−$body)"
    }

    /** Builds the [InputMode.RESULT] state after a successful `=`. */
    fun resultState(originalExpression: String, canonicalResult: String): InputState =
        InputState(
            expression = literal(canonicalResult),
            mode = InputMode.RESULT,
            preEqualsExpression = originalExpression,
        )

    /** Appends one `)` per unclosed `(` (spec §6 step 2). */
    fun autoClose(expression: String): String {
        val unclosed = unclosedParens(expression)
        return if (unclosed > 0) expression + ")".repeat(unclosed) else expression
    }

    /** Number of `(` characters minus number of `)` characters. */
    fun unclosedParens(expression: String): Int =
        expression.count { it == '(' } - expression.count { it == ')' }

    private enum class Category { EMPTY, LPAREN, OP_RUN, VALUE }

    private fun applyEditingOrResult(
        state: InputState,
        action: InputAction,
        hasAns: Boolean,
    ): InputState {
        val resultMode = state.mode == InputMode.RESULT
        val expression = state.expression
        val tokens = tokenize(expression)
        val category = category(tokens)
        return when (action) {
            is InputAction.Digit -> appendDigit(state, action.digit, resultMode, tokens, category)
            is InputAction.Fn -> {
                val token = functionToken(action.fn)
                editing(if (resultMode) token else expression + token)
            }
            is InputAction.InsertValue -> {
                val literal = action.literal
                when {
                    resultMode -> editing(literal)
                    category == Category.VALUE &&
                        tokens.lastOrNull()?.let { isNumberToken(it) } == true ->
                        editing(expression + "×" + literal)
                    else -> editing(expression + literal)
                }
            }
            is InputAction.Decimal -> when {
                resultMode -> editing("0.")
                category == Category.EMPTY ||
                    category == Category.LPAREN ||
                    category == Category.OP_RUN -> editing(expression + "0.")
                else -> {
                    val last = tokens.last()
                    if (isNumberToken(last)) {
                        if (last.contains('.') || last.contains('E')) {
                            state
                        } else {
                            editing(expression + ".")
                        }
                    } else {
                        editing(expression + "×0.")
                    }
                }
            }
            is InputAction.Add -> appendOperator(state, '+')
            is InputAction.Multiply -> appendOperator(state, '×')
            is InputAction.Divide -> appendOperator(state, '÷')
            is InputAction.Power -> appendOperator(state, '^')
            is InputAction.Subtract -> appendSubtract(state)
            is InputAction.Percent -> appendPostfix(state, "%")
            is InputAction.Factorial -> appendPostfix(state, "!")
            is InputAction.Square -> appendPostfix(state, "^2")
            is InputAction.LeftParen -> editing(if (resultMode) "(" else expression + "(")
            is InputAction.RightParen -> {
                if (unclosedParens(expression) > 0 && category == Category.VALUE) {
                    editing(expression + ")")
                } else {
                    state
                }
            }
            is InputAction.Reciprocal -> reciprocal(expression)
            is InputAction.Pi -> editing(if (resultMode) "π" else expression + "π")
            is InputAction.E -> editing(if (resultMode) "e" else expression + "e")
            is InputAction.Ans -> if (!hasAns) {
                state
            } else {
                editing(if (resultMode) "ANS" else expression + "ANS")
            }
            is InputAction.Backspace, is InputAction.Clear -> state // handled by apply
        }
    }

    private fun appendDigit(
        state: InputState,
        digit: Int,
        resultMode: Boolean,
        tokens: List<String>,
        category: Category,
    ): InputState {
        val expression = state.expression
        if (resultMode) return editing(digit.toString())
        if (category == Category.VALUE) {
            val last = tokens.last()
            if (isNumberToken(last) && last == "0") {
                return editing(expression.dropLast(last.length) + digit.toString())
            }
            return editing(expression + digit.toString())
        }
        return editing(expression + digit.toString())
    }

    private fun appendOperator(state: InputState, op: Char): InputState {
        val base = continueEditing(state)
        val tokens = tokenize(base.expression)
        return when (category(tokens)) {
            Category.EMPTY, Category.LPAREN -> state
            Category.VALUE -> editing(base.expression + op)
            Category.OP_RUN -> editing(
                base.expression.dropLast(trailingOperatorRun(tokens).length) + op,
            )
        }
    }

    private fun appendSubtract(state: InputState): InputState {
        val base = continueEditing(state)
        val tokens = tokenize(base.expression)
        return when (category(tokens)) {
            Category.EMPTY, Category.LPAREN, Category.VALUE -> editing(base.expression + "−")
            Category.OP_RUN -> {
                val run = trailingOperatorRun(tokens)
                if (run == "×" || run == "÷" || run == "^") {
                    editing(base.expression + "−")
                } else {
                    editing(base.expression.dropLast(run.length) + "−")
                }
            }
        }
    }

    private fun appendPostfix(state: InputState, token: String): InputState {
        val base = continueEditing(state)
        val tokens = tokenize(base.expression)
        return if (category(tokens) == Category.VALUE) {
            editing(base.expression + token)
        } else {
            state
        }
    }

    private fun reciprocal(expression: String): InputState {
        if (expression.isEmpty()) return editing("1÷(")
        val closes = maxOf(0, unclosedParens(expression)) + 1
        return editing("1÷(" + expression + ")".repeat(closes))
    }

    private fun backspace(state: InputState): InputState {
        if (state.mode == InputMode.RESULT) {
            return InputState(
                expression = state.preEqualsExpression ?: "",
                mode = InputMode.EDITING,
                preEqualsExpression = null,
            )
        }
        val expression = state.expression
        if (expression.isEmpty()) return state
        val token = MULTI_CHAR_TOKENS_LONGEST_FIRST.firstOrNull { expression.endsWith(it) }
        val shortened = if (token != null) {
            expression.dropLast(token.length)
        } else {
            expression.dropLast(1)
        }
        return editing(shortened)
    }

    private fun editing(expression: String): InputState =
        InputState(expression = expression, mode = InputMode.EDITING, preEqualsExpression = null)

    /** RESULT-mode continue actions edit the result expression as a fresh EDITING state. */
    private fun continueEditing(state: InputState): InputState =
        if (state.mode == InputMode.RESULT) editing(state.expression) else state

    private fun tokenize(expression: String): List<String> {
        val tokens = ArrayList<String>()
        var i = 0
        val n = expression.length
        while (i < n) {
            val c = expression[i]
            if (c in '0'..'9' || c == '.') {
                val start = i
                while (i < n && expression[i] in '0'..'9') i++
                if (i < n && expression[i] == '.') {
                    i++
                    while (i < n && expression[i] in '0'..'9') i++
                }
                if (i < n && expression[i] == 'E') {
                    var j = i + 1
                    if (j < n && (expression[j] == '+' || expression[j] == '-')) j++
                    if (j < n && expression[j] in '0'..'9') {
                        while (j < n && expression[j] in '0'..'9') j++
                        i = j
                    }
                }
                tokens.add(expression.substring(start, i))
                continue
            }
            val multi = MULTI_CHAR_TOKENS_LONGEST_FIRST.firstOrNull {
                expression.startsWith(it, i)
            }
            if (multi != null) {
                tokens.add(multi)
                i += multi.length
                continue
            }
            tokens.add(c.toString())
            i++
        }
        return tokens
    }

    private fun category(tokens: List<String>): Category {
        val last = tokens.lastOrNull() ?: return Category.EMPTY
        return when {
            last.endsWith("(") -> Category.LPAREN
            isOperatorToken(last) -> Category.OP_RUN
            else -> Category.VALUE
        }
    }

    private fun isOperatorToken(token: String): Boolean =
        token == "+" || token == "−" || token == "×" || token == "÷" || token == "^"

    private fun isNumberToken(token: String): Boolean =
        token.isNotEmpty() && (token[0] in '0'..'9' || token[0] == '.')

    /** Trailing maximal run of operator tokens as a string (`"×−"`, `"+"`, …). */
    private fun trailingOperatorRun(tokens: List<String>): String {
        var start = tokens.size
        while (start > 0 && isOperatorToken(tokens[start - 1])) start--
        return tokens.subList(start, tokens.size).joinToString("")
    }

    private fun functionToken(fn: Fn): String = when (fn) {
        Fn.SIN -> "sin("
        Fn.COS -> "cos("
        Fn.TAN -> "tan("
        Fn.ASIN -> "asin("
        Fn.ACOS -> "acos("
        Fn.ATAN -> "atan("
        Fn.LN -> "ln("
        Fn.LOG -> "log("
        Fn.SQRT -> "√("
        Fn.CBRT -> "∛("
    }

    private fun isZeroBody(body: String): Boolean =
        body.isNotEmpty() && body.any { it == '0' } && body.all { it == '0' || it == '.' }
}
