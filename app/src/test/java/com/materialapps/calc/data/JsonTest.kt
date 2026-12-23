package com.materialapps.calc.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonTest {

    private fun parse(text: String): JsonValue? = Json.parse(text)

    @Test
    fun roundTripNestedDocument() {
        val value = JsonValue.JsonObject(
            linkedMapOf(
                "version" to JsonValue.JsonLong(1),
                "empty" to JsonValue.JsonArray(emptyList()),
                "flag" to JsonValue.JsonBool(true),
                "off" to JsonValue.JsonBool(false),
                "nothing" to JsonValue.JsonNull,
                "nested" to JsonValue.JsonObject(
                    linkedMapOf(
                        "list" to JsonValue.JsonArray(
                            listOf<JsonValue>(
                                JsonValue.JsonString("a"),
                                JsonValue.JsonLong(-17),
                                JsonValue.JsonBool(false),
                                JsonValue.JsonNull,
                                JsonValue.JsonObject(
                                    linkedMapOf("deep" to JsonValue.JsonArray(listOf(JsonValue.JsonLong(0)))),
                                ),
                            ),
                        ),
                        "name" to JsonValue.JsonString("calc"),
                    ),
                ),
            ),
        )
        val encoded = Json.stringify(value)
        val decoded = parse(encoded)
        assertEquals(value, decoded)
        assertEquals(encoded, Json.stringify(decoded!!))
    }

    @Test
    fun encodesEscapesAndKeepsNonAsciiRaw() {
        val text = "q\" b\\ nl\n cr\r tab\t bs\b ff\u000C ctl\u0001 minus\u2212 nbsp\u00A0 emoji\uD83D\uDE00"
        val encoded = Json.stringify(JsonValue.JsonString(text))
        assertTrue(encoded.contains("\\\""))
        assertTrue(encoded.contains("\\\\"))
        assertTrue(encoded.contains("\\n"))
        assertTrue(encoded.contains("\\r"))
        assertTrue(encoded.contains("\\t"))
        assertTrue(encoded.contains("\\b"))
        assertTrue(encoded.contains("\\f"))
        assertTrue(encoded.contains("\\u0001"))
        assertTrue(encoded.contains("\u2212"))
        assertTrue(encoded.contains("\u00A0"))
        assertTrue(encoded.contains("\uD83D\uDE00"))
        assertTrue(!encoded.contains("\n"))
        assertTrue(!encoded.contains("\t"))
        assertEquals(JsonValue.JsonString(text), parse(encoded))
    }

    @Test
    fun parsesEscapesAndUnicodeEscapes() {
        val text = "\"a\\\"b\\\\c\\/d\\b\\f\\n\\r\\te\\u2212f\\u00A0g\\uD83D\\uDE00\""
        val expected = "a\"b\\c/d\b\u000C\n\r\te\u2212f\u00A0g\uD83D\uDE00"
        assertEquals(JsonValue.JsonString(expected), parse(text))
    }

    @Test
    fun parsesIntegersIncludingLongExtremes() {
        assertEquals(JsonValue.JsonLong(0L), parse("0"))
        assertEquals(JsonValue.JsonLong(0L), parse("-0"))
        assertEquals(JsonValue.JsonLong(42L), parse("42"))
        assertEquals(JsonValue.JsonLong(-17L), parse("-17"))
        assertEquals(JsonValue.JsonLong(Long.MAX_VALUE), parse(Long.MAX_VALUE.toString()))
        assertEquals(JsonValue.JsonLong(Long.MIN_VALUE), parse(Long.MIN_VALUE.toString()))
        assertEquals(Long.MAX_VALUE.toString(), Json.stringify(JsonValue.JsonLong(Long.MAX_VALUE)))
        assertEquals(Long.MIN_VALUE.toString(), Json.stringify(JsonValue.JsonLong(Long.MIN_VALUE)))
    }

    @Test
    fun rejectsOutOfRangeAndNonIntegerNumbers() {
        assertNull(parse("9223372036854775808"))
        assertNull(parse("-9223372036854775809"))
        assertNull(parse("01"))
        assertNull(parse("-01"))
        assertNull(parse("-"))
        assertNull(parse("1.5"))
        assertNull(parse("1e3"))
        assertNull(parse("+1"))
        assertNull(parse(".5"))
    }

    @Test
    fun malformedInputsReturnNull() {
        val malformed = listOf(
            "",
            "   ",
            "{",
            "[",
            "{\"a\":}",
            "{\"a\":1,}",
            "[1,]",
            "[,1]",
            "[1 2]",
            "bare",
            "tru",
            "nul",
            "falsey",
            "\"unclosed",
            "\"bad\\xescape\"",
            "\"\\u12\"",
            "\"\\u12G4\"",
            "\"raw\nnewline\"",
            "{\"a\" 1}",
            "{\"a\":1} extra",
            "{\"a\":1} {\"b\":2}",
            "{'a':1}",
            "{\"a\":1,,\"b\":2}",
            "[1,2",
            "null null",
        )
        for (input in malformed) {
            assertNull("Expected null for <$input>", parse(input))
        }
    }

    @Test
    fun whitespaceIsIgnoredAroundTokens() {
        val text = " \t\r\n { \"a\" : [ 1 , -2 , true , false , null ] , \"b\" : { } } \n"
        val expected = JsonValue.JsonObject(
            linkedMapOf(
                "a" to JsonValue.JsonArray(
                    listOf<JsonValue>(
                        JsonValue.JsonLong(1),
                        JsonValue.JsonLong(-2),
                        JsonValue.JsonBool(true),
                        JsonValue.JsonBool(false),
                        JsonValue.JsonNull,
                    ),
                ),
                "b" to JsonValue.JsonObject(emptyMap()),
            ),
        )
        assertEquals(expected, parse(text))
    }

    @Test
    fun excessNestingIsRejectedWithoutThrowing() {
        val deep = "[".repeat(200) + "]".repeat(200)
        assertNull(parse(deep))
        assertTrue(parse("[]") != null)
    }

    @Test
    fun primitivesParse() {
        assertEquals(JsonValue.JsonBool(true), parse("true"))
        assertEquals(JsonValue.JsonBool(false), parse("false"))
        assertNotNull(parse("null"))
        assertEquals(JsonValue.JsonString(""), parse("\"\""))
        assertEquals("null", Json.stringify(JsonValue.JsonNull))
        assertEquals("\"x\"", Json.stringify(JsonValue.JsonString("x")))
        assertEquals("[1,2]", Json.stringify(JsonValue.JsonArray(listOf(JsonValue.JsonLong(1), JsonValue.JsonLong(2)))))
    }
}
