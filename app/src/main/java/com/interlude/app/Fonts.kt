@file:OptIn(ExperimentalTextApi::class)

package com.interlude.app

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/**
 * The fonts you can pick in Settings > Font. All of them are bundled in res/font, because Interlude
 * has no internet permission and cannot download anything. All are free under the SIL Open Font License;
 * the license texts are in the FONT_LICENSES folder and INTER_LICENSE.txt. Keep them in the project.
 *
 * To add a font: put the .ttf in res/font (lowercase letters, digits and underscores only), then add one
 * line to [FontChoices]. Use [variable] for a variable font (one file, every weight) and [FontFamily] for static files.
 */
data class FontDef(
    val id: String,
    val label: String,
    /** Short mood line shown under the name in Settings. */
    val vibe: String,
    val family: FontFamily
)

/** The weights the app actually uses. */
private val usedWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

/** One variable-font file, expanded into the four weights the app uses. */
private fun variable(res: Int): FontFamily = FontFamily(
    usedWeights.map { w ->
        Font(resId = res, weight = w, style = FontStyle.Normal, variationSettings = FontVariation.Settings(w, FontStyle.Normal))
    }
)

val FontChoices: List<FontDef> = listOf(
    FontDef("inter", "Inter", "Clean and neutral", Inter),
    FontDef("nunito", "Nunito", "Soft and rounded", variable(R.font.nunito_var)),
    FontDef("quicksand", "Quicksand", "Light and airy", variable(R.font.quicksand_var)),
    FontDef("grotesk", "Space Grotesk", "Modern study desk", variable(R.font.space_grotesk_var)),
    FontDef("lora", "Lora", "Bookish serif", variable(R.font.lora_var)),
    FontDef(
        "courier", "Courier Prime", "Typewriter notes",
        FontFamily(
            Font(R.font.courier_prime_regular, FontWeight.Normal),
            Font(R.font.courier_prime_bold, FontWeight.Bold)
        )
    ),
    // Patrick Hand has one weight only. Android fakes the bold where the app asks for it.
    FontDef("patrick", "Patrick Hand", "Handwritten margin notes", FontFamily(Font(R.font.patrick_hand_regular, FontWeight.Normal))),
    FontDef("caveat", "Caveat", "Cursive notebook", variable(R.font.caveat_var))
)

/** Falls back to Inter, so a setting saved by another version never breaks the app. */
fun fontOf(id: String): FontDef = FontChoices.firstOrNull { it.id == id } ?: FontChoices[0]

/** Shown in the font list so each option is previewed with a real sentence. */
const val FONT_SAMPLE = "Finish the reading, then scroll."
