package com.interlude.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun everyPaletteAccentHasReadableInk() {
        Palettes.forEach { p ->
            listOf(p.accentLight to false, p.accentDark to true).forEach { (accent, dark) ->
                val ratio = contrast(accent, onAccent(accent, dark))
                assertTrue("${p.id} accent contrast $ratio", ratio >= 3.0)
            }
        }
    }

    @Test
    fun everyPalettePrimaryAndLinkReadable() {
        Palettes.forEach { p ->
            listOf(false, true).forEach { dark ->
                val primary = if (dark) p.dark else p.light
                val onPrimary = onAccent(primary, dark)
                val bg = if (dark) Color(0xFF131312) else Color.White
                val link = linkColor(p, dark)
                val r1 = contrast(onPrimary, primary)
                val r2 = contrast(link, bg)
                assertTrue("${p.id} onPrimary contrast $r1", r1 >= 4.5)
                assertTrue("${p.id} link contrast $r2", r2 >= 4.5)
            }
        }
    }

    @Test
    fun textAmberReadableOnEveryLightAndDarkSurface() {
        val light = tone("warn", false)
        listOf(Color.White, Color(0xFFF7F5F0), light.bg).forEach { bg ->
            val r = contrast(light.fg, bg)
            assertTrue("light text amber on $bg is $r", r >= 4.5)
        }
        val dark = tone("warn", true)
        listOf(Color(0xFF131312), Color(0xFF232321), dark.bg).forEach { bg ->
            val r = contrast(dark.fg, bg)
            assertTrue("dark text amber on $bg is $r", r >= 4.5)
        }
    }

    @Test
    fun graphicAmberVisibleOnPageAndCardSurfaces() {
        listOf(Color.White, Color(0xFFF7F5F0)).forEach { bg ->
            val r = contrast(graphicWarn(false), bg)
            assertTrue("light graphic amber on $bg is $r", r >= 3.0)
        }
        listOf(Color(0xFF131312), Color(0xFF232321)).forEach { bg ->
            val r = contrast(graphicWarn(true), bg)
            assertTrue("dark graphic amber on $bg is $r", r >= 3.0)
        }
    }

    @Test
    fun darkAmberIsUnchanged() {
        assertTrue(tone("warn", true).fg == Color(0xFFD2B463))
        assertTrue(graphicWarn(true) == Color(0xFFD2B463))
    }
}
