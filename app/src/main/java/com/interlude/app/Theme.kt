package com.interlude.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * Design rules for the whole app:
 *  - Flat colors only. No gradients, no see-through panels, no glow.
 *  - 60-30-10 per theme: neutral (60%), main color (30%), accent (10%).
 *  - One font at a time (Inter by default; the user picks another in Settings > Font, see Fonts.kt).
 *    Sizes: 12, 14, 16, 20, 28, 48. Spacing: 4 for tight gaps, then 8, 12, 16, 24.
 * The only other colors are status tones (ok, warning, bad), which are muted and used for text and small pills.
 */

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

private fun style(family: FontFamily, size: Int, weight: FontWeight, line: Double) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.em,
    letterSpacing = 0.sp
)

/** Line heights are relative (em), so they stay readable at every size. */
fun typographyFor(family: FontFamily): Typography = Typography(
    displayLarge = style(family, 48, FontWeight.Bold, 1.1),
    displayMedium = style(family, 48, FontWeight.Bold, 1.1),
    displaySmall = style(family, 28, FontWeight.Bold, 1.2),
    headlineLarge = style(family, 28, FontWeight.Bold, 1.2),
    headlineMedium = style(family, 28, FontWeight.Bold, 1.2),
    headlineSmall = style(family, 20, FontWeight.SemiBold, 1.25),
    titleLarge = style(family, 20, FontWeight.SemiBold, 1.25),
    titleMedium = style(family, 16, FontWeight.SemiBold, 1.35),
    titleSmall = style(family, 14, FontWeight.SemiBold, 1.35),
    bodyLarge = style(family, 16, FontWeight.Normal, 1.45),
    bodyMedium = style(family, 14, FontWeight.Normal, 1.45),
    bodySmall = style(family, 12, FontWeight.Normal, 1.4),
    labelLarge = style(family, 14, FontWeight.Medium, 1.3),
    labelMedium = style(family, 12, FontWeight.Medium, 1.3),
    labelSmall = style(family, 12, FontWeight.Medium, 1.3)
)

/** A main color (30%) and its own accent (10%), each in a light and a dark version. */
data class PaletteDef(
    val id: String,
    val label: String,
    val light: Color,
    val dark: Color,
    val onDark: Color,
    val accentLight: Color,
    val accentDark: Color,
    /** Supporter-only theme. */
    val locked: Boolean = false
)




val Palettes = listOf(
    PaletteDef(
        id = "mono",
        label = "Mono",
        light = Color(0xFF55534E),
        dark = Color(0xFFAAA69C),
        onDark = Color(0xFFE5E2DA),
        accentLight = Color(0xFF625D54),
        accentDark = Color(0xFF68645C)
    ),
    PaletteDef(
        id = "sage",
        label = "Sage",
        light = Color(0xFF75A982),
        dark = Color(0xFF85B38D),
        onDark = Color(0xFFD4E5D2),
        accentLight = Color(0xFF315F40),
        accentDark = Color(0xFF4D7554)
    ),
    PaletteDef(
        id = "clay",
        label = "Clay",
        light = Color(0xFFE28A65),
        dark = Color(0xFFD58D70),
        onDark = Color(0xFFF2D7C9),
        accentLight = Color(0xFF98452F),
        accentDark = Color(0xFF96583F)
    ),
    PaletteDef(
        id = "rose",
        label = "Rose",
        light = Color(0xFFD77E9B),
        dark = Color(0xFFD18BA1),
        onDark = Color(0xFFF1D6DF),
        accentLight = Color(0xFF8E3858),
        accentDark = Color(0xFF934F66)
    ),
    PaletteDef(
        id = "olive",
        label = "Olive",
        light = Color(0xFFA5AC58),
        dark = Color(0xFFAEB66A),
        onDark = Color(0xFFE5E8C5),
        accentLight = Color(0xFF5C6524),
        accentDark = Color(0xFF68713A)
    ),
    PaletteDef(
        id = "sand",
        label = "Sand",
        light = Color(0xFFC5A36C),
        dark = Color(0xFFC6A675),
        onDark = Color(0xFFF0E4CE),
        accentLight = Color(0xFF78552E),
        accentDark = Color(0xFF806746)
    ),
    PaletteDef(
        id = "lilac",
        label = "Lilac",
        light = Color(0xFFA184C4),
        dark = Color(0xFFA98CCB),
        onDark = Color(0xFFE6D9F2),
        accentLight = Color(0xFF5D3C85),
        accentDark = Color(0xFF6B548D)
    ),
    PaletteDef(
        id = "sky",
        label = "Sky",
        light = Color(0xFF69B5ED),
        dark = Color(0xFF78B1DD),
        onDark = Color(0xFFD8EAF8),
        accentLight = Color(0xFF205E8B),
        accentDark = Color(0xFF416B91)
    )
)


/** Falls back to the first palette, so a setting saved by an older version never breaks the app. */
fun paletteOf(id: String): PaletteDef = Palettes.firstOrNull { it.id == id } ?: Palettes[0]

/** The palette to actually use: supporter themes fall back to the default if the user isn't a supporter. */
fun effectivePalette(st: AppState): String {
    val p = paletteOf(st.settings.palette)
    return if (p.locked && !st.supporter) Palettes[0].id else p.id
}

@Composable
fun isDarkMode(mode: String): Boolean = when (mode) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
}

/** True when the current Material colors are the dark ones. */
@Composable
fun isDarkColors(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Muted status colors for small labels. Only these exist besides the accent. */
data class Tone(val bg: Color, val fg: Color)

fun tone(kind: String, dark: Boolean): Tone = when (kind) {
    "ok" -> if (dark) Tone(Color(0xFF243329), Color(0xFFA9CDB4)) else Tone(Color(0xFFE3ECE5), Color(0xFF2F5D3E))
    "warn" -> if (dark) Tone(Color(0xFF352E1B), Color(0xFFD2B463)) else Tone(Color(0xFFF0EAD6), Color(0xFF915F03))
    "bad" -> if (dark) Tone(Color(0xFF3A2622), Color(0xFFE2A99F)) else Tone(Color(0xFFF1E1DE), Color(0xFF8A3A2E))
    else -> if (dark) Tone(Color(0xFF2A2A27), Color(0xFFB4B3AC)) else Tone(Color(0xFFE8E7E1), Color(0xFF55544E))
}

/**
 * Amber for shapes (ring segment, streak flame, Gantt bars). Shapes only need 3:1, so light mode can use a
 * brighter gold than [tone]("warn").fg, which is the amber for text and needs 4.5:1. Dark mode uses one value.
 */
fun graphicWarn(dark: Boolean): Color = if (dark) Color(0xFFD2B463) else Color(0xFFB68619)

/**
 * Border for things you tap or type into (unselected pills, text fields). The decorative hairline
 * [outline] is only about 2:1 on the page, which is too faint to find a control by; this is about 3.5:1.
 */
@Composable
fun controlOutline(): Color = if (isDarkColors()) Color(0xFF6E6D66) else Color(0xFF8C8678)

@Composable
fun cardSurface(): Color = if (isDarkColors()) Color(0xFF232321) else Color(0xFFF7F5F0)

@Composable
fun cardBorder(): Color = if (isDarkColors()) Color(0xFF4A4A43) else Color(0xFF9C9484)

@Composable
fun usageTrack(): Color = if (isDarkColors()) Color(0xFF3A3A34) else Color(0xFFD9D5CB)

/** Fill for rings and bars: the dark accent clears 3:1 on light pages; primary already does in dark. */
@Composable
fun graphicAccent(): Color = if (isDarkColors()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

@Composable
fun linkColor(): Color {
    val dark = isDarkColors()
    val p = Palettes.firstOrNull { if (dark) it.dark == MaterialTheme.colorScheme.primary else it.light == MaterialTheme.colorScheme.primary } ?: Palettes[0]
    return linkColor(p, dark)
}

/** Ink on an accent: pick white or ink by measured contrast, so mid-tones don't get the wrong one. */
internal fun onAccent(accent: Color, dark: Boolean): Color {
    val ink = if (dark) Color(0xFF131312) else Color(0xFF1D1D1B)
    val la = accent.luminance().toDouble()
    fun ratio(candidate: Color): Double {
        val lc = candidate.luminance().toDouble()
        return (maxOf(la, lc) + 0.05) / (minOf(la, lc) + 0.05)
    }
    return if (ratio(Color.White) >= ratio(ink)) Color.White else ink
}

/** Link/small-text colour: accentLight in light mode, dark in dark mode (meets 4.5:1). */
fun linkColor(palette: PaletteDef, dark: Boolean): Color =
    if (dark) palette.dark else palette.accentLight

@Composable
fun InterludeTheme(
    palette: String, mode: String, font: String = "inter", tickAnim: String = TICK_POP,
    content: @Composable () -> Unit
) {
    val p = paletteOf(palette)
    val typography = remember(font) { typographyFor(fontOf(font).family) }
    val scheme = if (isDarkMode(mode)) {
        val bg = Color(0xFF131312)
        val surface = Color(0xFF1C1C1A)
        val raised = Color(0xFF2A2A27)
        val ink = Color(0xFFECEBE6)
        darkColorScheme(
            primary = p.dark, onPrimary = onAccent(p.dark, true),
            primaryContainer = raised, onPrimaryContainer = ink,
            secondary = p.accentDark, onSecondary = onAccent(p.accentDark, true),
            secondaryContainer = raised, onSecondaryContainer = ink,
            tertiary = p.dark, onTertiary = onAccent(p.dark, true),
            tertiaryContainer = raised, onTertiaryContainer = ink,
            background = bg, onBackground = ink,
            surface = surface, onSurface = ink,
            surfaceVariant = raised, onSurfaceVariant = Color(0xFF9A9993),
            surfaceTint = surface,
            inverseSurface = ink, inverseOnSurface = bg, inversePrimary = p.light,
            error = Color(0xFFE39A90), onError = Color(0xFF2B0F0B),
            errorContainer = Color(0xFF3A2622), onErrorContainer = Color(0xFFE2A99F),
            outline = Color(0xFF34342F), outlineVariant = Color(0xFF34342F),
            scrim = Color.Black,
            surfaceBright = surface, surfaceDim = bg,
            surfaceContainerLowest = bg, surfaceContainerLow = surface, surfaceContainer = surface,
            surfaceContainerHigh = surface, surfaceContainerHighest = raised
        )
    } else {
        val bg = Color(0xFFFFFFFF)
        val surface = Color(0xFFFFFFFF)
        val raised = Color(0xFFEAE8E2)
        val ink = Color(0xFF1D1D1B)
        lightColorScheme(
            primary = p.light, onPrimary = onAccent(p.light, false),
            primaryContainer = raised, onPrimaryContainer = ink,
            secondary = p.accentLight, onSecondary = onAccent(p.accentLight, false),
            secondaryContainer = raised, onSecondaryContainer = ink,
            tertiary = p.light, onTertiary = onAccent(p.light, false),
            tertiaryContainer = raised, onTertiaryContainer = ink,
            background = bg, onBackground = ink,
            surface = surface, onSurface = ink,
            surfaceVariant = raised, onSurfaceVariant = Color(0xFF6B6A64),
            surfaceTint = surface,
            inverseSurface = ink, inverseOnSurface = bg, inversePrimary = p.dark,
            error = Color(0xFFA13B30), onError = Color.White,
            errorContainer = Color(0xFFF1E1DE), onErrorContainer = Color(0xFF8A3A2E),
            outline = Color(0xFFBFB9AC), outlineVariant = Color(0xFFBFB9AC),
            scrim = Color.Black,
            surfaceBright = surface, surfaceDim = bg,
            surfaceContainerLowest = surface, surfaceContainerLow = surface, surfaceContainer = surface,
            surfaceContainerHigh = surface, surfaceContainerHighest = raised
        )
    }
    MaterialTheme(colorScheme = scheme, typography = typography) {
        // Every CheckCircle below reads the chosen tick animation from here.
        CompositionLocalProvider(LocalTickAnim provides tickAnim, content = content)
    }
}
