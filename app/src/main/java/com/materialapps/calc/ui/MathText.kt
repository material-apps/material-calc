package com.materialapps.calc.ui

/** Unicode Left-to-Right Isolate (U+2066). */
const val LRI = '\u2066'

/** Unicode Pop Directional Isolate (U+2069). */
const val PDI = '\u2069'

/**
 * Wraps pure math [text] in Left-to-Right Isolate … Pop Directional Isolate so
 * expressions, results, and values stay LTR inside RTL layouts (spec §13).
 * Empty text is returned unchanged; text that is already wrapped in a single
 * balanced LRI…PDI pair is returned as-is, making this function idempotent.
 */
fun isolateLtr(text: String): String {
    if (text.isEmpty()) return text
    if (isSingleLtrWrap(text)) return text
    return "$LRI$text$PDI"
}

private fun isSingleLtrWrap(text: String): Boolean {
    if (text.length < 2 || text.first() != LRI || text.last() != PDI) return false
    var depth = 0
    for (index in text.indices) {
        when (text[index]) {
            LRI -> depth++
            PDI -> {
                depth--
                if (depth < 0 || (depth == 0 && index != text.lastIndex)) return false
            }
        }
    }
    return depth == 0
}
