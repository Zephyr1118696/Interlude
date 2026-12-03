
package com.interlude.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** Widgets can't use Jetpack Compose, so their colors live here as plain values. Same palette as the app. */
object WidgetTheme {
    fun isNight(ctx: Context): Boolean {
        val mode = Store.state.value.settings.mode
        if (mode == "dark") return true
        if (mode == "light") return false
        val flags = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return flags == Configuration.UI_MODE_NIGHT_YES
    }

    fun bgRes(ctx: Context): Int =
        if (isNight(ctx)) R.drawable.widget_bg_dark else R.drawable.widget_bg

    fun rowRes(ctx: Context): Int =
        if (isNight(ctx)) R.drawable.widget_row_bg_dark else R.drawable.widget_row_bg

    // Parsed once at class load: widgets are drawn often and these never change.
    private val inkDark = Color.parseColor("#ECEBE6")
    private val inkLight = Color.parseColor("#1D1D1B")
    private val mutedDark = Color.parseColor("#9A9993")
    private val mutedLight = Color.parseColor("#6B6A64")
    private val overDark = Color.parseColor("#E39A90")
    private val overLight = Color.parseColor("#A13B30")

    fun ink(ctx: Context): Int = if (isNight(ctx)) inkDark else inkLight

    fun muted(ctx: Context): Int = if (isNight(ctx)) mutedDark else mutedLight

    fun over(ctx: Context): Int = if (isNight(ctx)) overDark else overLight

    /** Amber for text (time labels). The values live in Theme.kt so the app and widgets cannot drift apart. */
    fun soonText(ctx: Context): Int = tone("warn", isNight(ctx)).fg.toArgb()

    /** Amber for shapes (Gantt bars). */
    fun soonGraphic(ctx: Context): Int = graphicWarn(isNight(ctx)).toArgb()

    private val accentLight = mapOf(
        "mono" to "#55534E",
        "sage" to "#75A982",
        "clay" to "#E28A65",
        "rose" to "#D77E9B",
        "olive" to "#A5AC58",
        "sand" to "#C5A36C",
        "lilac" to "#A184C4",
        "sky" to "#69B5ED"
    )

    private val accentDark = mapOf(
        "mono" to "#AAA69C",
        "sage" to "#85B38D",
        "clay" to "#D58D70",
        "rose" to "#D18BA1",
        "olive" to "#AEB66A",
        "sand" to "#C6A675",
        "lilac" to "#A98CCB",
        "sky" to "#78B1DD"
    )

    /** The theme's accent, in the user's chosen theme. */
    fun accent(ctx: Context): Int {
        val id = effectivePalette(Store.state.value)
        val hex = if (isNight(ctx)) accentDark[id] else accentLight[id]
        return Color.parseColor(hex ?: "#55534E")
    }
}
