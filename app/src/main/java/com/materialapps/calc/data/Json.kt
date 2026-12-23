package com.materialapps.calc.data

/**
 * Minimal JSON value model covering the schemas used by history and backup
 * persistence: objects with string keys, arrays, strings, integers (Long),
 * booleans, and null. No floating-point numbers are needed (spec §8).
 */
sealed interface JsonValue {
    data class JsonObject(val fields: Map<String, JsonValue>) : JsonValue
    data class JsonArray(val items: List<JsonValue>) : JsonValue
    data class JsonString(val value: String) : JsonValue
    data class JsonLong(val value: Long) : JsonValue
    data class JsonBool(val value: Boolean) : JsonValue
    data object JsonNull : JsonValue
}

/**
 * Small pure-Kotlin JSON encoder/decoder (no Android or third-party
 * dependencies, JVM-testable). [parse] never throws: malformed input,
 * trailing content, non-integer numbers, or out-of-range integers yield null.
 */
object Json {

    private const val MAX_DEPTH = 64

    fun stringify(value: JsonValue): String = buildString {
        writeValue(value)
    }

    fun parse(text: String): JsonValue? = Parser(text).parseDocument()

    private fun StringBuilder.writeValue(value: JsonValue) {
        when (value) {
            is JsonValue.JsonObject -> {
                append('{')
                var first = true
                for ((key, child) in value.fields) {
                    if (!first) append(',')
                    first = false
                    writeString(key)
                    append(':')
                    writeValue(child)
                }
                append('}')
            }

            is JsonValue.JsonArray -> {
                append('[')
                value.items.forEachIndexed { index, child ->
                    if (index > 0) append(',')
                    writeValue(child)
                }
                append(']')
            }

            is JsonValue.JsonString -> writeString(value.value)
            is JsonValue.JsonLong -> append(value.value.toString())
            is JsonValue.JsonBool -> append(if (value.value) "true" else "false")
            JsonValue.JsonNull -> append("null")
        }
    }

    private fun StringBuilder.writeString(value: String) {
        append('"')
        for (c in value) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (c.code < 0x20) {
                        append("\\u")
                        append(c.code.toString(16).padStart(4, '0'))
                    } else {
                        append(c)
                    }
                }
            }
        }
        append('"')
    }

    private class Parser(private val text: String) {
        private var pos = 0

        fun parseDocument(): JsonValue? {
            skipWhitespace()
            val value = parseValue(0) ?: return null
            skipWhitespace()
            return if (pos == text.length) value else null
        }

        private fun peek(): Char = if (pos < text.length) text[pos] else '\u0000'

        private fun skipWhitespace() {
            while (pos < text.length) {
                when (text[pos]) {
                    ' ', '\t', '\n', '\r' -> pos++
                    else -> return
                }
            }
        }

        private fun parseValue(depth: Int): JsonValue? {
            if (depth > MAX_DEPTH) return null
            skipWhitespace()
            if (pos >= text.length) return null
            return when (text[pos]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> parseString()?.let { JsonValue.JsonString(it) }
                't' -> literal("true", JsonValue.JsonBool(true))
                'f' -> literal("false", JsonValue.JsonBool(false))
                'n' -> literal("null", JsonValue.JsonNull)
                else -> parseInteger()
            }
        }

        private fun literal(word: String, value: JsonValue): JsonValue? {
            if (!text.startsWith(word, pos)) return null
            pos += word.length
            return value
        }

        private fun parseObject(depth: Int): JsonValue? {
            pos++ // consume '{'
            val fields = LinkedHashMap<String, JsonValue>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return JsonValue.JsonObject(fields)
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') return null
                val key = parseString() ?: return null
                skipWhitespace()
                if (peek() != ':') return null
                pos++
                val value = parseValue(depth + 1) ?: return null
                fields[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonValue.JsonObject(fields)
                    }

                    else -> return null
                }
            }
        }

        private fun parseArray(depth: Int): JsonValue? {
            pos++ // consume '['
            val items = ArrayList<JsonValue>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return JsonValue.JsonArray(items)
            }
            while (true) {
                val value = parseValue(depth + 1) ?: return null
                items.add(value)
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonValue.JsonArray(items)
                    }

                    else -> return null
                }
            }
        }

        private fun parseString(): String? {
            if (peek() != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < text.length) {
                val c = text[pos++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> {
                        if (pos >= text.length) return null
                        when (text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) return null
                                var code = 0
                                for (i in 0 until 4) {
                                    val digit = hexDigit(text[pos + i]) ?: return null
                                    code = code * 16 + digit
                                }
                                pos += 4
                                sb.append(code.toChar())
                            }

                            else -> return null
                        }
                    }

                    c.code < 0x20 -> return null
                    else -> sb.append(c)
                }
            }
            return null
        }

        private fun hexDigit(c: Char): Int? = when (c) {
            in '0'..'9' -> c - '0'
            in 'a'..'f' -> c - 'a' + 10
            in 'A'..'F' -> c - 'A' + 10
            else -> null
        }

        private fun parseInteger(): JsonValue? {
            val start = pos
            if (peek() == '-') pos++
            when (peek()) {
                '0' -> {
                    pos++
                    // Leading zeros are not valid JSON numbers.
                    if (peek() in '0'..'9') return null
                }

                in '1'..'9' -> {
                    while (peek() in '0'..'9') pos++
                }

                else -> return null
            }
            val numberText = text.substring(start, pos)
            val value = numberText.toLongOrNull() ?: return null
            return JsonValue.JsonLong(value)
        }
    }
}
