package com.materialapps.calc

/** Default theme seed (#FFC107, brand yellow). */
const val DEFAULT_SEED_ARGB = 0xFFFFC107.toInt()

/** Monochrome preset seed (#6F6B72), rendered with `SchemeMonochrome`. */
const val MONOCHROME_SEED_ARGB = 0xFF6F6B72.toInt()

/**
 * The 22 collection seed presets in STYLE.md §1 spectrum order (ARGB):
 * lime, yellow, amber, orange, cyan, green, blue, teal, red, pink, purple, sepia, olive,
 * ocean, rose, lavender, paper, moss, slate, wisteria, sand, monochrome.
 * Monochrome stays last; the default seed remains yellow (#FFC107).
 */
val PRESETS_ARGB: List<Int> = listOf(
    0xFFCDDC39.toInt(), // lime
    DEFAULT_SEED_ARGB, // yellow
    0xFFFFB300.toInt(), // amber
    0xFFFB8C00.toInt(), // orange
    0xFF00BCD4.toInt(), // cyan
    0xFF4CAF50.toInt(), // green
    0xFF2196F3.toInt(), // blue
    0xFF009688.toInt(), // teal
    0xFFF44336.toInt(), // red
    0xFFE91E63.toInt(), // pink
    0xFF9C27B0.toInt(), // purple
    0xFF9C6644.toInt(), // sepia
    0xFF6B7F3C.toInt(), // olive
    0xFF2F6690.toInt(), // ocean
    0xFFA34462.toInt(), // rose
    0xFF7156A8.toInt(), // lavender
    0xFFC9A26B.toInt(), // paper
    0xFF8A9A5B.toInt(), // moss
    0xFF607D8B.toInt(), // slate
    0xFF9C8AC4.toInt(), // wisteria
    0xFFC2A878.toInt(), // sand
    MONOCHROME_SEED_ARGB, // monochrome
)

/** Index of [seedArgb] in [PRESETS_ARGB], or -1 when the seed is not a preset. */
fun presetIndexOf(seedArgb: Int): Int = PRESETS_ARGB.indexOf(seedArgb)
