package com.interlude.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
    PaletteDef("graphite", "Graphite", Color(0xFF3B3B38), Color(0xFFCFCEC8), Color(0xFF1A1A18), Color(0xFF7F7A72), Color(0xFF8E867E)),
    PaletteDef("sage", "Sage", Color(0xFF4E6B5A), Color(0xFF9DB8A6), Color(0xFF12201A), Color(0xFFA9BA96), Color(0xFF6E926A)),
    PaletteDef("clay", "Clay", Color(0xFF9C5F47), Color(0xFFD7A48F), Color(0xFF2A1710), Color(0xFFD9A87C), Color(0xFFB76F4A)),
    PaletteDef("rose", "Rose", Color(0xFF9A5566), Color(0xFFD6A0AE), Color(0xFF2A1219), Color(0xFFC47E8E), Color(0xFFB06E80)),
    PaletteDef("olive", "Olive", Color(0xFF667338), Color(0xFFB4C27A), Color(0xFF1E2409), Color(0xFFB9BE8C), Color(0xFF7D8E4A)),
    PaletteDef("sand", "Sand", Color(0xFF7D6E51), Color(0xFFCDBD9B), Color(0xFF241D0E), Color(0xFFC2A87C), Color(0xFFA69166)),
    PaletteDef("amethyst", "Amethyst", Color(0xFF6B4F8C), Color(0xFFB8A0D6), Color(0xFF1F1528), Color(0xFFC7AED4), Color(0xFF8A75A8)),
    PaletteDef("sapphire", "Sapphire", Color(0xFF3F5F8A), Color(0xFF9BB7DA), Color(0xFF101A28), Color(0xFF6E94C2), Color(0xFF5A7FA8))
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
    "warn" -> if (dark) Tone(Color(0xFF352E1B), Color(0xFFD2B463)) else Tone(Color(0xFFF0EAD6), Color(0xFF6E5414))
    "bad" -> if (dark) Tone(Color(0xFF3A2622), Color(0xFFE2A99F)) else Tone(Color(0xFFF1E1DE), Color(0xFF8A3A2E))
    else -> if (dark) Tone(Color(0xFF2A2A27), Color(0xFFB4B3AC)) else Tone(Color(0xFFE8E7E1), Color(0xFF55544E))
}

/**
 * Border for things you tap or type into (unselected pills, text fields). The decorative hairline
 * [outline] is only about 2:1 on the page, which is too faint to find a control by; this is about 3.5:1.
 */
@Composable
fun controlOutline(): Color = if (isDarkColors()) Color(0xFF6E6D66) else Color(0xFF8C8678)

/** Ink on an accent: only rings and strokes use it, so 3:1 is the target. */
internal fun onAccent(accent: Color, dark: Boolean): Color =
    if (accent.luminance() < 0.4f) Color.White else if (dark) Color(0xFF131312) else Color(0xFF1D1D1B)

@Composable
fun InterludeTheme(palette: String, mode: String, font: String = "inter", content: @Composable () -> Unit) {
    val p = paletteOf(palette)
    val typography = remember(font) { typographyFor(fontOf(font).family) }
    val scheme = if (isDarkMode(mode)) {
        val bg = Color(0xFF131312)
        val surface = Color(0xFF1C1C1A)
        val raised = Color(0xFF2A2A27)
        val ink = Color(0xFFECEBE6)
        darkColorScheme(
            primary = p.dark, onPrimary = p.onDark,
            primaryContainer = raised, onPrimaryContainer = ink,
            secondary = p.accentDark, onSecondary = onAccent(p.accentDark, true),
            secondaryContainer = raised, onSecondaryContainer = ink,
            tertiary = p.dark, onTertiary = p.onDark,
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
            primary = p.light, onPrimary = Color.White,
            primaryContainer = raised, onPrimaryContainer = ink,
            secondary = p.accentLight, onSecondary = onAccent(p.accentLight, false),
            secondaryContainer = raised, onSecondaryContainer = ink,
            tertiary = p.light, onTertiary = Color.White,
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
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
