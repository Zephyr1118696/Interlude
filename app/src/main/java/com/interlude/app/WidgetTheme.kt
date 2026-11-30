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

    private val accentLight = mapOf(
        "graphite" to "#7F7A72", "sage" to "#A9BA96", "clay" to "#D9A87C", "rose" to "#C47E8E",
        "olive" to "#B9BE8C", "sand" to "#C2A87C", "amethyst" to "#C7AED4", "sapphire" to "#6E94C2"
    )
    private val accentDark = mapOf(
        "graphite" to "#8E867E", "sage" to "#6E926A", "clay" to "#B76F4A", "rose" to "#B06E80",
        "olive" to "#7D8E4A", "sand" to "#A69166", "amethyst" to "#8A75A8", "sapphire" to "#5A7FA8"
    )

    /** The theme's accent, in the user's chosen theme. */
    fun accent(ctx: Context): Int {
        val id = effectivePalette(Store.state.value)
        val hex = if (isNight(ctx)) accentDark[id] else accentLight[id]
        return Color.parseColor(hex ?: "#7F7A72")
    }
}
