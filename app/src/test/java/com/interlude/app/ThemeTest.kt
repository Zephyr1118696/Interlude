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
    fun everyPaletteInkIsReadableOnItsPage() {
        Palettes.forEach { p ->
            val light = contrast(p.accentInkLight, Color.White)
            val dark = contrast(p.accentInkDark, Color(0xFF131312))
            assertTrue("${p.id} light ink contrast $light", light >= 3.0)
            assertTrue("${p.id} dark ink contrast $dark", dark >= 3.0)
        }
    }
}
