package com.materialapps.calc.data

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Result of parsing a history backup document (spec §8). */
sealed interface BackupParseResult {
    data class Success(val entries: List<HistoryEntry>) : BackupParseResult
    object UnsupportedVersion : BackupParseResult
    object Invalid : BackupParseResult
}

/**
 * History backup export/import (spec §8):
 * `{"version":1,"entries":[{"e":..,"r":..,"v":..,"t":..}]}`, newest first.
 */
object HistoryBackup {

    const val VERSION = 1L

    /** Maximum accepted backup document size (2 MiB); larger imports fail cleanly. */
    const val MAX_BYTES = 2 * 1024 * 1024

    /**
     * Reads a UTF-8 backup document from [input], returning null once it exceeds
     * [maxBytes]. Bounded while reading so an oversized file is never buffered whole.
     */
    fun readText(input: InputStream, maxBytes: Int = MAX_BYTES): String? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(READ_BUFFER_BYTES)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (out.size() + read > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray().toString(Charsets.UTF_8)
    }

    private const val READ_BUFFER_BYTES = 8 * 1024

    fun export(entries: List<HistoryEntry>): String {
        val root = JsonValue.JsonObject(
            linkedMapOf(
                "version" to JsonValue.JsonLong(VERSION),
                "entries" to JsonValue.JsonArray(entries.map { HistoryCodec.encodeEntry(it) }),
            ),
        )
        return Json.stringify(root)
    }

    fun parse(json: String?): BackupParseResult {
        val root = json?.let { Json.parse(it) } as? JsonValue.JsonObject
            ?: return BackupParseResult.Invalid
        val entries = root.fields["entries"] as? JsonValue.JsonArray
            ?: return BackupParseResult.Invalid
        val version = root.fields["version"] as? JsonValue.JsonLong
            ?: return BackupParseResult.Invalid
        if (version.value != VERSION) return BackupParseResult.UnsupportedVersion
        return BackupParseResult.Success(HistoryCodec.decodeEntries(entries))
    }
}
