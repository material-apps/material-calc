package com.materialapps.calc.data

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Randomized round-trip, truncation, and mutation fuzzing for the pure JSON
 * history codec and backup format (spec §8).
 *
 * Strings cover quotes, backslashes, whitespace/control characters, and
 * unicode text; timestamps cover negative and extreme Long values.
 */
class CodecFuzzTest {

    private val specialChars = listOf(
        "a", "Z", "0", "9", " ", "-", "_", "\"", "\\", "/", "\n", "\r", "\t", "\b", "\u000C",
        "\u0000", "\u0001", "\u0002", "\u001F", "\u007F",
        "−", "÷", "π", "⁻¹", "عربى", "中文", "😀", "\u00A0", "\u2212",
    )
    private val extremeTimestamps = listOf(
        Long.MIN_VALUE,
        Long.MAX_VALUE,
        -1L,
        0L,
        1L,
        -1_700_000_000_000L,
    )
    private val mutationChars = listOf(
        '"', '\\', '{', '}', '[', ']', ':', ',', '\n', '\r', '\t', '\u0000', '\u0001',
        '−', '中', 'e', 'E', '+', '-', '9', '0', '.', ' ',
    )

    private fun randomText(random: Random): String {
        val length = random.nextInt(0, 25)
        return buildString {
            repeat(length) {
                when (random.nextInt(4)) {
                    0 -> append(random.nextInt(0, 0x20).toChar())
                    1 -> append(specialChars[random.nextInt(specialChars.size)])
                    2 -> append(random.nextInt(0x20, 0x7F).toChar())
                    else -> append(specialChars[random.nextInt(specialChars.size)])
                }
            }
        }
    }

    private fun randomTimestamp(random: Random): Long =
        if (random.nextInt(4) == 0) {
            extremeTimestamps[random.nextInt(extremeTimestamps.size)]
        } else {
            random.nextLong()
        }

    private fun randomEntries(random: Random, count: Int): List<HistoryEntry> =
        (0 until count).map {
            HistoryEntry(
                expression = randomText(random),
                displayResult = randomText(random),
                rawValue = randomText(random),
                timestamp = randomTimestamp(random),
            )
        }

    private fun randomMutationChar(random: Random): Char = when (random.nextInt(4)) {
        0 -> mutationChars[random.nextInt(mutationChars.size)]
        1 -> random.nextInt(0x20, 0x7F).toChar()
        2 -> random.nextInt(0, 0x10000).toChar()
        else -> mutationChars[random.nextInt(mutationChars.size)]
    }

    @Test
    fun randomEntryListsRoundTripThroughCodecAndBackup() {
        val random = Random(20261227)
        repeat(120) { case ->
            val entries = randomEntries(random, random.nextInt(0, 21))
            val encoded = HistoryCodec.encode(entries)
            val decoded = HistoryCodec.decode(encoded)
            assertEquals("case $case codec entries", entries, decoded)
            assertTrue("case $case codec cap", decoded.size <= MAX_HISTORY_ENTRIES)
            assertEquals("case $case encode stability", encoded, HistoryCodec.encode(decoded))

            val exported = HistoryBackup.export(entries)
            val parsed = HistoryBackup.parse(exported)
            assertEquals("case $case backup parse", BackupParseResult.Success(entries), parsed)
            val restored = (parsed as BackupParseResult.Success).entries
            assertTrue("case $case backup cap", restored.size <= MAX_HISTORY_ENTRIES)
            assertEquals("case $case backup entries", entries, restored)
            assertEquals("case $case export stability", exported, HistoryBackup.export(restored))
        }
    }

    @Test
    fun quotesBackslashesControlsUnicodeAndExtremeTimestampsRoundTrip() {
        val entries = listOf(
            HistoryEntry(
                expression = "q\"b\\n\n\r\t\u0001\u0000 − ÷ π ⁻¹ عربى 中文 😀",
                displayResult = "−1,234.5\u00A0",
                rawValue = "-1234.5",
                timestamp = Long.MIN_VALUE,
            ),
            HistoryEntry(
                expression = "中文😀\\\"",
                displayResult = "1.5E-12",
                rawValue = "1.5E-12",
                timestamp = Long.MAX_VALUE,
            ),
            HistoryEntry(
                expression = "\u0001\u001F\u007F",
                displayResult = "0.000000001",
                rawValue = "0.000000001",
                timestamp = -1L,
            ),
        )
        val encoded = HistoryCodec.encode(entries)
        assertEquals(entries, HistoryCodec.decode(encoded))
        val exported = HistoryBackup.export(entries)
        assertEquals(BackupParseResult.Success(entries), HistoryBackup.parse(exported))
    }

    @Test
    fun truncationsAndMutationsNeverThrowAndKeepDecodeInvariants() {
        val random = Random(20261228)
        val bases = ArrayList<String>()
        repeat(8) {
            val entries = randomEntries(random, random.nextInt(0, 9))
            bases.add(HistoryCodec.encode(entries))
            bases.add(HistoryBackup.export(entries))
        }
        bases.add(
            HistoryCodec.encode(
                listOf(HistoryEntry("q\"b\\\n\u0001", "π÷2", "−1.5E-12", -42L)),
            ),
        )
        bases.add(
            HistoryBackup.export(
                listOf(HistoryEntry("中文😀", "1,5", "1.5", Long.MIN_VALUE)),
            ),
        )

        fun checkVariant(variant: String, label: String) {
            val decoded = HistoryCodec.decode(variant)
            assertTrue("$label: decoded above cap (${decoded.size})", decoded.size <= MAX_HISTORY_ENTRIES)
            assertEquals(
                "$label: decoded entries unstable",
                decoded,
                HistoryCodec.decode(HistoryCodec.encode(decoded)),
            )

            val backup = HistoryBackup.parse(variant)
            when (backup) {
                is BackupParseResult.Success -> {
                    assertTrue(
                        "$label: backup entries above cap (${backup.entries.size})",
                        backup.entries.size <= MAX_HISTORY_ENTRIES,
                    )
                    assertEquals(
                        "$label: backup entries unstable",
                        backup.entries,
                        HistoryCodec.decode(HistoryCodec.encode(backup.entries)),
                    )
                }

                BackupParseResult.Invalid -> Unit
                BackupParseResult.UnsupportedVersion -> Unit
            }

            val parsedJson = Json.parse(variant)
            assertTrue("$label: JSON result type", parsedJson == null || parsedJson is JsonValue)
        }

        for (base in bases) {
            val labelBase = base.take(40)
            if (base.length <= 200) {
                for (end in 0..base.length) {
                    checkVariant(base.substring(0, end), "prefix $end of <$labelBase>")
                }
            }
            repeat(100) {
                val end = random.nextInt(0, base.length + 1)
                checkVariant(base.substring(0, end), "sampled prefix $end of <$labelBase>")
            }
        }

        repeat(200) { case ->
            val base = bases[random.nextInt(bases.size)]
            if (base.isNotEmpty()) {
                val index = random.nextInt(base.length)
                val kind = random.nextInt(3)
                val variant = when (kind) {
                    0 -> base.substring(0, index) +
                        randomMutationChar(random) +
                        base.substring(index + 1)

                    1 -> base.substring(0, index) + base.substring(index + 1)
                    else -> base.substring(0, index) +
                        randomMutationChar(random) +
                        base.substring(index)

                }
                checkVariant(variant, "mutation $case kind $kind")
            }
        }
    }
}
