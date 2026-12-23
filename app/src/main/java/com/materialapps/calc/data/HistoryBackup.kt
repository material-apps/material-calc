package com.materialapps.calc.data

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
