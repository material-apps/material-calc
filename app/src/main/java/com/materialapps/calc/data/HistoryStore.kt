package com.materialapps.calc.data

/**
 * Codec for the `history_json` preference (spec §8): a JSON array of
 * `{"e","r","v","t"}` objects, newest first.
 */
object HistoryCodec {

    fun encode(entries: List<HistoryEntry>): String =
        Json.stringify(JsonValue.JsonArray(entries.map { encodeEntry(it) }))

    fun decode(json: String?): List<HistoryEntry> {
        val parsed = json?.let { Json.parse(it) } as? JsonValue.JsonArray ?: return emptyList()
        return decode(parsed)
    }

    internal fun decode(array: JsonValue.JsonArray): List<HistoryEntry> = decodeEntries(array)

    internal fun encodeEntry(entry: HistoryEntry): JsonValue.JsonObject = JsonValue.JsonObject(
        linkedMapOf(
            "e" to JsonValue.JsonString(entry.expression),
            "r" to JsonValue.JsonString(entry.displayResult),
            "v" to JsonValue.JsonString(entry.rawValue),
            "t" to JsonValue.JsonLong(entry.timestamp),
        ),
    )

    internal fun decodeEntry(value: JsonValue): HistoryEntry? {
        val obj = value as? JsonValue.JsonObject ?: return null
        val expression = (obj.fields["e"] as? JsonValue.JsonString)?.value ?: return null
        val displayResult = (obj.fields["r"] as? JsonValue.JsonString)?.value ?: return null
        val rawValue = (obj.fields["v"] as? JsonValue.JsonString)?.value ?: return null
        val timestamp = (obj.fields["t"] as? JsonValue.JsonLong)?.value ?: return null
        return HistoryEntry(expression, displayResult, rawValue, timestamp)
    }

    internal fun decodeEntries(array: JsonValue.JsonArray): List<HistoryEntry> =
        array.items.mapNotNull { decodeEntry(it) }.take(MAX_HISTORY_ENTRIES)
}

/**
 * Pure transformations for the newest-first history list (spec §8).
 */
object HistoryStore {

    const val MAX_ENTRIES = MAX_HISTORY_ENTRIES

    fun add(entries: List<HistoryEntry>, entry: HistoryEntry): List<HistoryEntry> =
        (listOf(entry) + entries).take(MAX_ENTRIES)

    fun removeAt(entries: List<HistoryEntry>, index: Int): List<HistoryEntry> {
        if (index !in entries.indices) return entries
        return entries.filterIndexed { i, _ -> i != index }
    }

    fun clear(): List<HistoryEntry> = emptyList()

    fun restore(entries: List<HistoryEntry>): List<HistoryEntry> = entries.take(MAX_ENTRIES)
}
