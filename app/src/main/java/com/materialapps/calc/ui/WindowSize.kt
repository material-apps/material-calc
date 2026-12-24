package com.materialapps.calc.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** Shared maximum content width for single-column screens on larger windows (STYLE.md §7). */
val ExpandedContentMaxWidth = 840.dp

/** Font scale at or above which key labels step down and settings values stack. */
internal const val LargeFontScaleThreshold = 1.5f

/**
 * Window width size classes from STYLE.md §7 (pure, JVM-testable).
 *
 * Compact < 600dp, Medium 600–839dp, Expanded 840–1199dp, Large 1200–1599dp,
 * Extra-large ≥ 1600dp.
 */
enum class WindowSize {
    COMPACT,
    MEDIUM,
    EXPANDED,
    LARGE,
    EXTRA_LARGE;

    /** True from Expanded upward: the calculator uses the two-pane history layout. */
    val isExpanded: Boolean get() = ordinal >= EXPANDED.ordinal

    companion object {
        const val MEDIUM_MIN_WIDTH_DP = 600
        const val EXPANDED_MIN_WIDTH_DP = 840
        const val LARGE_MIN_WIDTH_DP = 1200
        const val EXTRA_LARGE_MIN_WIDTH_DP = 1600

        fun fromWidthDp(widthDp: Int): WindowSize = when {
            widthDp < MEDIUM_MIN_WIDTH_DP -> COMPACT
            widthDp < EXPANDED_MIN_WIDTH_DP -> MEDIUM
            widthDp < LARGE_MIN_WIDTH_DP -> EXPANDED
            widthDp < EXTRA_LARGE_MIN_WIDTH_DP -> LARGE
            else -> EXTRA_LARGE
        }
    }
}

/** Reads the current window size class from the configuration (same source as sibling apps). */
@Composable
fun rememberWindowSize(): WindowSize {
    val configuration = LocalConfiguration.current
    return remember(configuration.screenWidthDp) {
        WindowSize.fromWidthDp(configuration.screenWidthDp)
    }
}

/** Arrangement of the calculator display and keypad inside the space it is given. */
enum class CalculatorLayout { SINGLE_PANE, TWO_COLUMN }

/**
 * Chooses the calculator arrangement from the available bounds (not the raw
 * window): medium-width panes and compact landscape panes (wider than tall) use
 * two columns so the keypad gets a full-height column and no row compresses
 * below 48dp; compact portrait keeps the single-column layout.
 */
fun calculatorLayoutFor(widthDp: Int, heightDp: Int): CalculatorLayout {
    val windowSize = WindowSize.fromWidthDp(widthDp)
    return when {
        windowSize.ordinal >= WindowSize.MEDIUM.ordinal -> CalculatorLayout.TWO_COLUMN
        widthDp > heightDp -> CalculatorLayout.TWO_COLUMN
        else -> CalculatorLayout.SINGLE_PANE
    }
}
