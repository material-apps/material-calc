package com.materialapps.calc.data

import androidx.compose.runtime.Immutable

/** Maximum number of history entries kept (spec §8). */
const val MAX_HISTORY_ENTRIES = 200

/**
 * One calculator history entry (spec §8).
 *
 * [expression] and [displayResult] are display strings using the decimal
 * separator active at creation; [rawValue] is the canonical value string
 * (spec §5 step 6); [timestamp] is epoch milliseconds UTC. [Immutable] for Compose.
 */
@Immutable
data class HistoryEntry(
    val expression: String,
    val displayResult: String,
    val rawValue: String,
    val timestamp: Long,
)
