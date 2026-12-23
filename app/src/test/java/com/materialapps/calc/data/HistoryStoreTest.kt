package com.materialapps.calc.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStoreTest {

    private fun entry(index: Int): HistoryEntry =
        HistoryEntry("expr$index", "res$index", "v$index", 1_000L + index)

    @Test
    fun codecRoundTripPreservesFieldsAndUnicode() {
        val entries = listOf(
            HistoryEntry("1+1", "2", "2", 1_735_000_000_000L),
            HistoryEntry("π÷2", "1.57079632679", "1.57079632679", 0L),
            HistoryEntry("2e", "5.43656365692", "5.43656365692", Long.MAX_VALUE),
            HistoryEntry("2×3", "6", "6", -5L),
            HistoryEntry("q\"b\\nl\n", "a\u00A0b", "−1.5", 123L),
        )
        val json = HistoryCodec.encode(entries)
        assertEquals(entries, HistoryCodec.decode(json))
        assertEquals("[]", HistoryCodec.encode(emptyList()))
        assertEquals(emptyList<HistoryEntry>(), HistoryCodec.decode("[]"))
    }

    @Test
    fun decodeEmptyOrCorruptJsonYieldsEmptyList() {
        assertTrue(HistoryCodec.decode(null).isEmpty())
        assertTrue(HistoryCodec.decode("").isEmpty())
        assertTrue(HistoryCodec.decode("   ").isEmpty())
        assertTrue(HistoryCodec.decode("garbage").isEmpty())
        assertTrue(HistoryCodec.decode("{}").isEmpty())
        assertTrue(HistoryCodec.decode("{\"a\":1}").isEmpty())
        assertTrue(HistoryCodec.decode("null").isEmpty())
        assertTrue(HistoryCodec.decode("42").isEmpty())
        assertTrue(HistoryCodec.decode("\"str\"").isEmpty())
        assertTrue(HistoryCodec.decode("[{\"e\":\"a\",\"r\":\"b\",\"v\":\"c\",\"t\":1.5}]").isEmpty())
        assertTrue(HistoryCodec.decode("[{\"e\":\"a\"").isEmpty())
    }

    @Test
    fun decodeSkipsEntriesWithMissingOrWrongTypedFields() {
        val json = """
            [
              {"e":"1+1","r":"2","v":"2","t":10,"extra":"ignored"},
              {"e":"x","r":"y","v":"z"},
              {"r":"2","v":"2","t":3},
              {"e":"x","v":"2","t":3},
              {"e":"x","r":"2","t":3},
              {"e":1,"r":"2","v":"2","t":3},
              {"e":"x","r":2,"v":"2","t":3},
              {"e":"x","r":"2","v":true,"t":3},
              {"e":"x","r":"2","v":"2","t":"4"},
              {"e":"x","r":"2","v":"2","t":true},
              {"e":"x","r":"2","v":"2","t":null},
              "junk",
              null,
              7,
              [],
              {"e":"2×3","r":"6","v":"6","t":20}
            ]
        """.trimIndent()
        val expected = listOf(
            HistoryEntry("1+1", "2", "2", 10L),
            HistoryEntry("2×3", "6", "6", 20L),
        )
        assertEquals(expected, HistoryCodec.decode(json))
    }

    @Test
    fun decodeCapsAtFirst200AndPreservesNewestFirstOrder() {
        val items = (0 until 250).joinToString(",") { i ->
            "{\"e\":\"e$i\",\"r\":\"r$i\",\"v\":\"v$i\",\"t\":${1_000L + i}}"
        }
        val decoded = HistoryCodec.decode("[$items]")
        assertEquals(200, decoded.size)
        assertEquals(HistoryEntry("e0", "r0", "v0", 1_000L), decoded.first())
        assertEquals(HistoryEntry("e199", "r199", "v199", 1_199L), decoded.last())
        assertFalse(decoded.any { it.expression == "e200" })
    }

    @Test
    fun addPrependsNewestEntry() {
        val first = entry(1)
        val second = entry(2)
        assertEquals(listOf(first), HistoryStore.add(emptyList(), first))
        assertEquals(listOf(second, first), HistoryStore.add(listOf(first), second))
    }

    @Test
    fun addCapsAt200DroppingOldest() {
        val existing = (0 until 200).map { entry(it) }
        val updated = HistoryStore.add(existing, entry(999))
        assertEquals(HistoryStore.MAX_ENTRIES, updated.size)
        assertEquals(200, updated.size)
        assertEquals(entry(999), updated.first())
        assertEquals(entry(0), updated[1])
        assertEquals(entry(198), updated.last())
        assertFalse(updated.contains(entry(199)))
    }

    @Test
    fun removeAtHandlesEveryIndexAndOutOfRange() {
        val entries = listOf(entry(0), entry(1), entry(2))
        assertEquals(listOf(entry(1), entry(2)), HistoryStore.removeAt(entries, 0))
        assertEquals(listOf(entry(0), entry(2)), HistoryStore.removeAt(entries, 1))
        assertEquals(listOf(entry(0), entry(1)), HistoryStore.removeAt(entries, 2))
        assertEquals(entries, HistoryStore.removeAt(entries, 3))
        assertEquals(entries, HistoryStore.removeAt(entries, -1))
        assertEquals(entries, HistoryStore.removeAt(entries, 100))
        assertEquals(emptyList<HistoryEntry>(), HistoryStore.removeAt(emptyList(), 0))
    }

    @Test
    fun restoreCapsAt200AndKeepOrder() {
        val many = (0 until 250).map { entry(it) }
        val restored = HistoryStore.restore(many)
        assertEquals(200, restored.size)
        assertEquals(entry(0), restored.first())
        assertEquals(entry(199), restored.last())

        val small = listOf(entry(3), entry(2))
        assertEquals(small, HistoryStore.restore(small))
        assertEquals(emptyList<HistoryEntry>(), HistoryStore.restore(emptyList()))
    }

    @Test
    fun clearReturnsEmptyList() {
        assertTrue(HistoryStore.clear().isEmpty())
        assertEquals(emptyList<HistoryEntry>(), HistoryStore.clear())
    }
}
