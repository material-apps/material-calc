package com.materialapps.calc

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialapps.calc.data.DarkMode
import com.materialkolor.dynamiccolor.DynamicColor
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeMonochrome
import com.materialkolor.scheme.SchemeTonalSpot

/** Standard contrast level per STYLE.md §1 (0.0 standard). */
private const val ContrastLevel = 0.0

/**
 * Builds the app scheme from a user-selected seed with Material Color Utilities' official HCT
 * implementation.
 *
 * [SchemeTonalSpot] is the default Material You variant: calm, low-chroma accents around the
 * seed hue. The monochrome seed ([MONOCHROME_SEED_ARGB]) instead uses [SchemeMonochrome],
 * which drops chroma entirely and yields a genuine black/white/gray scheme. HCT maps the
 * exact Material 3 tonal steps and stays in gamut. [contrastLevel] follows the Material
 * contrast scale: 0.0 standard, 0.5 medium, 1.0 high. Wallpaper-based Dynamic Color still
 * comes from the platform on Android 12+; this runs when Dynamic Color is off or unavailable.
 */
private fun schemeFromSeed(seed: Color, dark: Boolean, contrastLevel: Double): ColorScheme {
    val seedArgb = seed.toArgb()
    val scheme = if (seedArgb == MONOCHROME_SEED_ARGB) {
        SchemeMonochrome(Hct.fromInt(seedArgb), dark, contrastLevel)
    } else {
        SchemeTonalSpot(Hct.fromInt(seedArgb), dark, contrastLevel)
    }
    val colors = MaterialDynamicColors()
    fun role(color: DynamicColor): Color = Color(color.getArgb(scheme))

    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = role(colors.primary()),
        onPrimary = role(colors.onPrimary()),
        primaryContainer = role(colors.primaryContainer()),
        onPrimaryContainer = role(colors.onPrimaryContainer()),
        inversePrimary = role(colors.inversePrimary()),
        secondary = role(colors.secondary()),
        onSecondary = role(colors.onSecondary()),
        secondaryContainer = role(colors.secondaryContainer()),
        onSecondaryContainer = role(colors.onSecondaryContainer()),
        tertiary = role(colors.tertiary()),
        onTertiary = role(colors.onTertiary()),
        tertiaryContainer = role(colors.tertiaryContainer()),
        onTertiaryContainer = role(colors.onTertiaryContainer()),
        error = role(colors.error()),
        onError = role(colors.onError()),
        errorContainer = role(colors.errorContainer()),
        onErrorContainer = role(colors.onErrorContainer()),
        background = role(colors.background()),
        onBackground = role(colors.onBackground()),
        surface = role(colors.surface()),
        onSurface = role(colors.onSurface()),
        surfaceVariant = role(colors.surfaceVariant()),
        onSurfaceVariant = role(colors.onSurfaceVariant()),
        surfaceDim = role(colors.surfaceDim()),
        surfaceBright = role(colors.surfaceBright()),
        surfaceContainerLowest = role(colors.surfaceContainerLowest()),
        surfaceContainerLow = role(colors.surfaceContainerLow()),
        surfaceContainer = role(colors.surfaceContainer()),
        surfaceContainerHigh = role(colors.surfaceContainerHigh()),
        surfaceContainerHighest = role(colors.surfaceContainerHighest()),
        outline = role(colors.outline()),
        outlineVariant = role(colors.outlineVariant()),
        inverseSurface = role(colors.inverseSurface()),
        inverseOnSurface = role(colors.inverseOnSurface()),
        scrim = role(colors.scrim()),
        surfaceTint = role(colors.surfaceTint()),
        primaryFixed = role(colors.primaryFixed()),
        primaryFixedDim = role(colors.primaryFixedDim()),
        onPrimaryFixed = role(colors.onPrimaryFixed()),
        onPrimaryFixedVariant = role(colors.onPrimaryFixedVariant()),
        secondaryFixed = role(colors.secondaryFixed()),
        secondaryFixedDim = role(colors.secondaryFixedDim()),
        onSecondaryFixed = role(colors.onSecondaryFixed()),
        onSecondaryFixedVariant = role(colors.onSecondaryFixedVariant()),
        tertiaryFixed = role(colors.tertiaryFixed()),
        tertiaryFixedDim = role(colors.tertiaryFixedDim()),
        onTertiaryFixed = role(colors.onTertiaryFixed()),
        onTertiaryFixedVariant = role(colors.onTertiaryFixedVariant()),
    )
}

/**
 * Inter is the readability family for UI and calculator content. It ships as one variable
 * font bundled unmodified; each weight entry reuses the same file and selects a real instance
 * through the `wght` axis instead of a synthetic bold. The system fallback chain covers
 * scripts it does not cover (Arabic, Bengali, Hindi, Urdu, CJK, Korean).
 */
val CalcFontFamily = FontFamily(
    Font(
        R.font.inter_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.inter_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.inter_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.inter_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

/**
 * Unbounded is the app style/chrome family. It ships as one variable font bundled unmodified;
 * each weight entry selects a real instance through the `wght` axis. Scripts it does not cover
 * (Arabic, Bengali, Greek, Hindi, Urdu, CJK, Korean) fall back to system Noto sans.
 */
val CalcDisplayFontFamily = FontFamily(
    Font(
        R.font.unbounded_variable,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.unbounded_variable,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.unbounded_variable,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.unbounded_variable,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

/**
 * Static 700-weight instance of Inter. The variable font's `wght` axis does not render bold
 * reliably on every platform text stack (notably API 26-27 variation handling), so real bold
 * spans use this dedicated instance.
 */
val CalcBoldFontFamily = FontFamily(
    Font(
        R.font.inter_bold,
        weight = FontWeight.Bold,
    ),
)

/**
 * Warm up Inter and Unbounded in every weight the UI uses once the first frame is on
 * screen, so opening search or history never pays for a first-time font parse. The measured
 * text is discarded.
 */
@Composable
fun PreloadCalcFont() {
    val measurer = rememberTextMeasurer()
    LaunchedEffect(measurer) {
        withFrameNanos { }
        listOf(CalcFontFamily, CalcDisplayFontFamily).forEach { family ->
            listOf(
                FontWeight.Normal,
                FontWeight.Medium,
                FontWeight.SemiBold,
                FontWeight.Bold,
            ).forEach { weight ->
                measurer.measure(
                    text = "Aa",
                    style = TextStyle(
                        fontFamily = family,
                        fontWeight = weight,
                        fontSize = 16.sp,
                    ),
                )
            }
        }
    }
}

private val BaseTypography = Typography()

/**
 * Material 3 splits the scale between two families: Unbounded carries the display, headline,
 * and titleLarge chrome slots (screen and sheet titles, empty-state headlines, the About
 * header), while Inter carries titleMedium/titleSmall, body, and label readability slots.
 * Material 3.5 adds 15 emphasized styles next to the baseline styles; each defaults to its own
 * heavier Material weight token, so copying only the family keeps those weights intact.
 * Components keep the baseline styles, so selected, action, and headline text opts into the
 * emphasized token explicitly at the call site.
 */
private val CalcTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = CalcDisplayFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = CalcDisplayFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = CalcDisplayFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = CalcDisplayFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = CalcDisplayFontFamily),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = CalcDisplayFontFamily),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = CalcDisplayFontFamily),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = CalcFontFamily),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = CalcFontFamily),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = CalcFontFamily),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = CalcFontFamily),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = CalcFontFamily),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = CalcFontFamily),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = CalcFontFamily),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = CalcFontFamily),
    displayLargeEmphasized = BaseTypography.displayLargeEmphasized.copy(fontFamily = CalcDisplayFontFamily),
    displayMediumEmphasized = BaseTypography.displayMediumEmphasized.copy(fontFamily = CalcDisplayFontFamily),
    displaySmallEmphasized = BaseTypography.displaySmallEmphasized.copy(fontFamily = CalcDisplayFontFamily),
    headlineLargeEmphasized = BaseTypography.headlineLargeEmphasized.copy(fontFamily = CalcDisplayFontFamily),
    headlineMediumEmphasized = BaseTypography.headlineMediumEmphasized.copy(fontFamily = CalcDisplayFontFamily),
    headlineSmallEmphasized = BaseTypography.headlineSmallEmphasized.copy(fontFamily = CalcDisplayFontFamily),
    titleLargeEmphasized = BaseTypography.titleLargeEmphasized.copy(fontFamily = CalcDisplayFontFamily),
    titleMediumEmphasized = BaseTypography.titleMediumEmphasized.copy(fontFamily = CalcFontFamily),
    titleSmallEmphasized = BaseTypography.titleSmallEmphasized.copy(fontFamily = CalcFontFamily),
    bodyLargeEmphasized = BaseTypography.bodyLargeEmphasized.copy(fontFamily = CalcFontFamily),
    bodyMediumEmphasized = BaseTypography.bodyMediumEmphasized.copy(fontFamily = CalcFontFamily),
    bodySmallEmphasized = BaseTypography.bodySmallEmphasized.copy(fontFamily = CalcFontFamily),
    labelLargeEmphasized = BaseTypography.labelLargeEmphasized.copy(fontFamily = CalcFontFamily),
    labelMediumEmphasized = BaseTypography.labelMediumEmphasized.copy(fontFamily = CalcFontFamily),
    labelSmallEmphasized = BaseTypography.labelSmallEmphasized.copy(fontFamily = CalcFontFamily),
)

/**
 * App shape scale. All steps follow the M3 Expressive tokens: 4/8/12/16dp for the
 * baseline slots, 20dp large-increased, 28dp extra-large (cards, dialogs), 32dp
 * extra-large-increased, and 48dp extra-extra-large. Components read these through
 * `MaterialTheme.shapes`, so cards and dialogs stay on the 28dp extra-large step.
 */
private val CalcShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)

/**
 * M3 Full token. Compose Material3 1.5's [Shapes] exposes the baseline and increased
 * steps but not Full, which is [CircleShape]. Keeping it next to the other scale steps
 * avoids raw 50% radii at call sites (search pill, selected rows, capsule keys).
 */
val Shapes.full: CornerBasedShape
    get() = CircleShape

/**
 * M3 None token. Compose Material3 1.5's [Shapes] omits None (0dp) until 1.6.0-alpha02;
 * exposed beside [full] so call sites never hardcode a zero corner radius.
 */
val Shapes.none: CornerBasedShape
    get() = RoundedCornerShape(0.dp)

/**
 * App theme.
 *
 * [themeSeedArgb] is the seed ARGB for the non-wallpaper scheme; the monochrome preset uses
 * `SchemeMonochrome`, all others use `SchemeTonalSpot`, both generated from the same seed in
 * light and dark variants at standard contrast (0.0). [dynamicColor] enables Android 12+
 * wallpaper Dynamic Color when true. [darkMode] resolves system/light/dark; the status and
 * navigation bar icon appearance follows the resolved dark state via `enableEdgeToEdge`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialCalcTheme(
    themeSeedArgb: Int = DEFAULT_SEED_ARGB,
    dynamicColor: Boolean = true,
    darkMode: DarkMode = DarkMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dark = when (darkMode) {
        DarkMode.SYSTEM -> isSystemInDarkTheme()
        DarkMode.LIGHT -> false
        DarkMode.DARK -> true
    }
    val colorScheme: ColorScheme = remember(themeSeedArgb, dynamicColor, dark) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

            // Dynamic Color unavailable (or disabled): the official HCT scheme drives the palette.
            else -> schemeFromSeed(Color(themeSeedArgb), dark, ContrastLevel)
        }
    }

    val activity = context as? ComponentActivity
    SideEffect {
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ) { dark },
            navigationBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ) { dark },
        )
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        shapes = CalcShapes,
        typography = CalcTypography,
        content = content,
    )
}
