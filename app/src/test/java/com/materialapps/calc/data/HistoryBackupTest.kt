package com.materialapps.calc.data

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryBackupTest {

    private fun entry(index: Int): HistoryEntry =
        HistoryEntry("expr$index", "res$index", "val$index", 1_700_000_000_000L + index)

    @Test
    fun exportEmptyIsExactMinimalJson() {
        assertEquals("{\"version\":1,\"entries\":[]}", HistoryBackup.export(emptyList()))
        assertEquals(
            BackupParseResult.Success(emptyList()),
            HistoryBackup.parse("{\"version\":1,\"entries\":[]}"),
        )
    }

    @Test
    fun exportParseRoundTripSeveralEntries() {
        val entries = listOf(
            HistoryEntry("1+1", "2", "2", 1_700_000_000_000L),
            HistoryEntry("π", "3.14159265359", "3.14159265359", 1_700_000_000_001L),
            HistoryEntry("q\"b\\", "a\u00A0b", "−0.5", 42L),
            HistoryEntry("2×3", "6", "6", Long.MIN_VALUE),
        )
        val json = HistoryBackup.export(entries)
        assertEquals(BackupParseResult.Success(entries), HistoryBackup.parse(json))
        assertEquals(entries, (HistoryBackup.parse(json) as BackupParseResult.Success).entries)
    }

    @Test
    fun unsupportedVersionIsReported() {
        for (version in listOf(0L, 2L, 3L, -1L, 999L)) {
            val json = "{\"version\":$version,\"entries\":[]}"
            assertEquals(
                "version $version",
                BackupParseResult.UnsupportedVersion,
                HistoryBackup.parse(json),
            )
        }
        val withEntries = "{\"version\":2,\"entries\":[{\"e\":\"1\",\"r\":\"1\",\"v\":\"1\",\"t\":1}]}"
        assertEquals(BackupParseResult.UnsupportedVersion, HistoryBackup.parse(withEntries))
    }

    @Test
    fun missingOrNonIntegerVersionIsInvalid() {
        val invalid = listOf(
            "{\"entries\":[]}",
            "{\"version\":\"1\",\"entries\":[]}",
            "{\"version\":1.0,\"entries\":[]}",
            "{\"version\":1.5,\"entries\":[]}",
            "{\"version\":true,\"entries\":[]}",
            "{\"version\":null,\"entries\":[]}",
            "{\"version\":[1],\"entries\":[]}",
        )
        for (json in invalid) {
            assertEquals("input <$json>", BackupParseResult.Invalid, HistoryBackup.parse(json))
        }
    }

    @Test
    fun malformedOrNonObjectJsonIsInvalid() {
        val invalid = listOf(
            null,
            "",
            "   ",
            "garbage",
            "[]",
            "null",
            "1",
            "\"json\"",
            "{\"version\":1",
            "{\"version\":1,\"entries\":[]} trailing",
            "{\"version\":1,\"entries\":[",
        )
        for (json in invalid) {
            assertEquals("input <$json>", BackupParseResult.Invalid, HistoryBackup.parse(json))
        }
    }

    @Test
    fun missingOrWrongTypedEntriesIsInvalid() {
        val invalid = listOf(
            "{\"version\":1}",
            "{\"version\":1,\"entries\":null}",
            "{\"version\":1,\"entries\":{}}",
            "{\"version\":1,\"entries\":\"[]\"}",
            "{\"version\":1,\"entries\":1}",
        )
        for (json in invalid) {
            assertEquals("input <$json>", BackupParseResult.Invalid, HistoryBackup.parse(json))
        }
    }

    @Test
    fun skipsMalformedEntriesAndKeepsValidOnes() {
        val json = """
            {
              "version": 1,
              "entries": [
                {"e":"1+1","r":"2","v":"2","t":10},
                {"e":"missing fields"},
                {"e":5,"r":"2","v":"2","t":11},
                {"e":"x","r":"2","v":"2","t":"12"},
                "junk",
                null,
                {"e":"2×3","r":"6","v":"6","t":20}
              ]
            }
        """.trimIndent()
        val expected = listOf(
            HistoryEntry("1+1", "2", "2", 10L),
            HistoryEntry("2×3", "6", "6", 20L),
        )
        assertEquals(BackupParseResult.Success(expected), HistoryBackup.parse(json))
    }

    @Test
    fun parseCapsAt200Entries() {
        val items = (0 until 250).joinToString(",") { i ->
            "{\"e\":\"e$i\",\"r\":\"r$i\",\"v\":\"v$i\",\"t\":${i + 1}}"
        }
        val result = HistoryBackup.parse("{\"version\":1,\"entries\":[$items]}")
        assertTrue(result is BackupParseResult.Success)
        val entries = (result as BackupParseResult.Success).entries
        assertEquals(200, entries.size)
        assertEquals("e0", entries.first().expression)
        assertEquals("e199", entries.last().expression)
    }

    @Test
    fun readTextAcceptsUpToByteLimit() {
        val json = "{\"version\":1,\"entries\":[]} \u00A0\u03C0"
        val bytes = json.toByteArray(Charsets.UTF_8)
        val exactly = ByteArrayInputStream(bytes)
        assertEquals(json, HistoryBackup.readText(exactly, maxBytes = bytes.size))
        val roomy = ByteArrayInputStream(bytes)
        assertEquals(json, HistoryBackup.readText(roomy, maxBytes = HistoryBackup.MAX_BYTES))
    }

    @Test
    fun readTextRejectsOversizedInput() {
        val bytes = ByteArray(HistoryBackup.MAX_BYTES + 1) { 'a'.code.toByte() }
        val over = ByteArrayInputStream(bytes)
        assertNull(HistoryBackup.readText(over))

        // Streams larger than one read buffer (8 KiB) still stop at the limit.
        val smallLimit = 20_000
        val large = ByteArrayInputStream(ByteArray(smallLimit + 1) { 'b'.code.toByte() })
        assertNull(HistoryBackup.readText(large, maxBytes = smallLimit))
        val within = ByteArrayInputStream(ByteArray(smallLimit) { 'c'.code.toByte() })
        assertEquals(smallLimit, HistoryBackup.readText(within, maxBytes = smallLimit)?.length)
    }

    @Test
    fun unknownFieldsAreIgnoredAndFieldOrderIsFree() {
        val json = """
            {
              "exportedAt": 123,
              "entries": [
                {"t": 7, "v": "3", "r": "3", "e": "1+2", "note": "extra"}
              ],
              "version": 1,
              "app": "Material Calc"
            }
        """.trimIndent()
        assertEquals(
            BackupParseResult.Success(listOf(HistoryEntry("1+2", "3", "3", 7L))),
            HistoryBackup.parse(json),
        )
    }
}
