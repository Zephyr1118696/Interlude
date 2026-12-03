package com.interlude.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.ColorUtils

/**
 * Draws the usage ring for the App usage widget. RemoteViews cannot draw shapes, so the ring is painted onto a Bitmap
 * and shown in an ImageView, the same way [GanttRenderer] does for the Deadlines widget. The numbers go in real
 * TextViews on top, so they scale with the user's font size and TalkBack can read them.
 */
object UsageRingRenderer {
    /** The ring's size and line width, in dp. */
    private const val SIZE_DP = 84f
    private const val STROKE_DP = 9f

    fun render(ctx: Context, view: UsageWidgetModel.View): Bitmap {
        val density = ctx.resources.displayMetrics.density
        val px = (SIZE_DP * density).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val stroke = STROKE_DP * density
        val inset = stroke / 2f
        val box = RectF(inset, inset, px - inset, px - inset)

        val color = when (view.kind) {
            UsageWidgetModel.Kind.OVER -> WidgetTheme.over(ctx)
            UsageWidgetModel.Kind.WARN -> WidgetTheme.soonGraphic(ctx)
            else -> WidgetTheme.accent(ctx)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }

        // The track: the whole ring, faint, so you can see how much room is left.
        paint.color = ColorUtils.setAlphaComponent(WidgetTheme.muted(ctx), 56)
        canvas.drawOval(box, paint)

        // The used part, clockwise from the top. With no limit there is nothing to measure, so just a calm full ring.
        paint.color = color
        when (view.kind) {
            UsageWidgetModel.Kind.NO_LIMIT -> {
                paint.color = ColorUtils.setAlphaComponent(color, 110)
                canvas.drawOval(box, paint)
            }
            else -> {
                // A used fraction too small to see would vanish; keep at least a dot once any time is used.
                val sweep = 360f * view.fraction
                if (sweep >= 360f) canvas.drawOval(box, paint)
                else if (view.fraction > 0f) canvas.drawArc(box, -90f, sweep.coerceAtLeast(1f), false, paint)
            }
        }
        return bmp
    }
}
