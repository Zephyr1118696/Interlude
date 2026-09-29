package com.interlude.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

/** Widgets can't use Jetpack Compose, so their colors live here as plain values. Same palette as the app. */
object WidgetTheme {
    fun isNight(ctx: Context): Boolean {
        val mode = Store.state.value.settings.mode
        if (mode == "dark") return true
        if (mode == "light") return false
        val flags = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return flags == Configuration.UI_MODE_NIGHT_YES
    }

    fun bgRes(ctx: Context): Int = if (isNight(ctx)) R.drawable.widget_bg_dark else R.drawable.widget_bg
    fun rowRes(ctx: Context): Int = if (isNight(ctx)) R.drawable.widget_row_bg_dark else R.drawable.widget_row_bg

    fun ink(ctx: Context): Int = Color.parseColor(if (isNight(ctx)) "#ECEBE6" else "#1D1D1B")
    fun muted(ctx: Context): Int = Color.parseColor(if (isNight(ctx)) "#9A9993" else "#6B6A64")
    fun over(ctx: Context): Int = Color.parseColor(if (isNight(ctx)) "#E39A90" else "#A13B30")
    fun soon(ctx: Context): Int = Color.parseColor(if (isNight(ctx)) "#D2B463" else "#6E5414")

    private val hexLight = mapOf(
        "sage" to "#4E6B5A", "clay" to "#9C5F47", "ochre" to "#8C6D1F", "rose" to "#9A5566",
        "graphite" to "#3B3B38", "olive" to "#667338", "sand" to "#7D6E51"
    )
    private val hexDark = mapOf(
        "sage" to "#9DB8A6", "clay" to "#D7A48F", "ochre" to "#CDB061", "rose" to "#D6A0AE",
        "graphite" to "#CFCEC8", "olive" to "#B4C27A", "sand" to "#CDBD9B"
    )

    /** The one accent color, in the user's chosen theme. */
    fun accent(ctx: Context): Int {
        val id = effectivePalette(Store.state.value)
        val hex = if (isNight(ctx)) hexDark[id] else hexLight[id]
        return Color.parseColor(hex ?: "#3B3B38")
    }
}
