package com.materialapps.calc.engine

/** Result of parsing an expression string into an [Expr]. */
sealed interface ParseResult {
    data class Success(val expr: Expr) : ParseResult
    data class Failure(val error: CalcError) : ParseResult
}

/**
 * Recursive-descent parser for the calculator grammar (spec §2).
 *
 * Grammar, lowest to highest precedence:
 * ```
 * expression -> term (('+' | '−') term)*
 * term       -> unary (('×' | '÷' | implicit '×') unary)*
 * unary      -> ('−' | '+') unary | power
 * power      -> postfix ('^' unary)?
 * postfix    -> primary ('!' | '%')*
 * primary    -> NUMBER | constant | '(' expression ')' | FUNCTION '(' expression ')'
 * ```
 *
 * Implicit multiplication is inserted whenever a value-starting token follows
 * a value-ending operand, at the same left-associative precedence as `×`/`÷`.
 */
object Parser {

    /**
     * Parses [input]. Never throws: malformed input yields
     * [ParseResult.Failure], with [CalcError.INCOMPLETE] when a value could
     * still follow and [CalcError.SYNTAX] for permanently invalid input.
     */
    fun parse(input: String): ParseResult {
        val tokens = when (val lexed = Lexer.tokenize(input)) {
            is LexResult.Success -> lexed.tokens
            is LexResult.Failure -> return ParseResult.Failure(lexed.error)
        }
        val state = ParserState(tokens)
        val expr = try {
            state.expression()
        } catch (e: ParseError) {
            return ParseResult.Failure(e.error)
        }
        return if (state.atEnd()) {
            ParseResult.Success(expr)
        } else {
            ParseResult.Failure(CalcError.SYNTAX)
        }
    }
}

/**
 * Recursion cap for nested parentheses, calls, prefix signs, and powers.
 * The input model caps expressions at 120 characters, so valid input is far
 * below this; deeper pathological input fails cleanly instead of overflowing
 * the stack.
 */
private const val MAX_NESTING = 256

/** Internal control-flow failure carrying the error to report. */
private class ParseError(val error: CalcError) : RuntimeException(null, null, false, false)

private class ParserState(private val tokens: List<Token>) {
    private var index = 0
    private var depth = 0

    fun atEnd(): Boolean = index >= tokens.size

    fun expression(): Expr {
        var left = term()
        while (true) {
            val token = peek()
            when (token) {
                Token.Plus, Token.Minus -> {
                    val op = if (token == Token.Plus) BinOp.ADD else BinOp.SUB
                    advance()
                    left = Binary(op, left, term())
                }
                else -> return left
            }
        }
    }

    private fun term(): Expr {
        var left = unary()
        while (true) {
            val token = peek()
            when {
                token == Token.Times || token == Token.Divide -> {
                    advance()
                    val op = if (token == Token.Times) BinOp.MUL else BinOp.DIV
                    left = Binary(op, left, unary())
                }
                token != null && startsValue(token) -> {
                    // Implicit ×: leave the value-starting token for unary().
                    left = Binary(BinOp.MUL, left, unary())
                }
                else -> return left
            }
        }
    }

    private fun unary(): Expr = when (peek()) {
        Token.Minus -> descend {
            advance()
            UnaryMinus(unary())
        }
        Token.Plus -> descend {
            advance()
            unary()
        }
        else -> power()
    }

    private fun power(): Expr {
        val base = postfix()
        if (peek() == Token.Power) {
            advance()
            val exponent = descend { unary() }
            return Binary(BinOp.POW, base, exponent)
        }
        return base
    }

    private fun postfix(): Expr {
        var node = primary()
        while (true) {
            val token = peek()
            when (token) {
                Token.Factorial -> {
                    advance()
                    node = Factorial(node)
                }
                Token.Percent -> {
                    advance()
                    node = Percent(node)
                }
                else -> return node
            }
        }
    }

    private fun primary(): Expr {
        val token = peek() ?: throw ParseError(CalcError.INCOMPLETE)
        return when (token) {
            is Token.Num -> {
                advance()
                Number(token.value)
            }
            is Token.Const -> {
                advance()
                Const(token.kind)
            }
            Token.LParen -> {
                advance()
                descend { expectRParen(expression()) }
            }
            is Token.Function -> {
                advance()
                val next = peek() ?: throw ParseError(CalcError.INCOMPLETE)
                if (next != Token.LParen) throw ParseError(CalcError.SYNTAX)
                advance()
                descend { FunctionCall(token.fn, expectRParen(expression())) }
            }
            else -> {
                // `)`, `%`, `!` or an operator with no left operand can never
                // become valid. (EOF was already mapped to INCOMPLETE above.)
                throw ParseError(CalcError.SYNTAX)
            }
        }
    }

    private fun expectRParen(inner: Expr): Expr {
        val next = peek() ?: throw ParseError(CalcError.INCOMPLETE)
        if (next != Token.RParen) throw ParseError(CalcError.SYNTAX)
        advance()
        return inner
    }

    private fun startsValue(token: Token): Boolean =
        token is Token.Num || token is Token.Const || token is Token.Function || token == Token.LParen

    private fun peek(): Token? = tokens.getOrNull(index)

    private fun advance() {
        index++
    }

    private inline fun <T> descend(block: () -> T): T {
        if (depth >= MAX_NESTING) throw ParseError(CalcError.SYNTAX)
        depth++
        try {
            return block()
        } finally {
            depth--
        }
    }
}
