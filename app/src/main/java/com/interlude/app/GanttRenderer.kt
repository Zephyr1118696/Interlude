package com.interlude.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Draws the deadline Gantt chart for the home-screen widget.
 *
 * Widgets (RemoteViews) cannot draw custom shapes, so the chart is painted onto a Bitmap and shown in an ImageView.
 * All coordinates below are in dp. The canvas is scaled to pixels once, at the start.
 *
 * Reading the chart: one row per important task with a deadline or a start-by. The bar starts at the start-by (or when
 * the task was added) and ends at the deadline. It is faded before the task starts and solid from the start until now.
 * A task with only a start-by has no end, so its bar runs to the edge with an arrow. The vertical line is now.
 * The rules live in [Gantt] so they can be tested. This file only draws.
 */
object GanttRenderer {
    private const val AXIS_H = 22f
    private const val ROW_H = 28f
    private const val BAR_H = 12f
    private const val MIN_BAR_W = 6f

    /** Tasks must already be filtered (important, not done, has a due date) and sorted by due date. */
    fun render(ctx: Context, tasks: List<Task>, chartW: Float, chartH: Float, now: Long): Bitmap {
        // Pixel size. Widgets have a memory limit for bitmaps, so shrink if the chart would be too big.
        val dm = ctx.resources.displayMetrics
        var scale = dm.density
        val maxBytes = dm.widthPixels.toDouble() * dm.heightPixels * 4.0 * 0.6
        val wantBytes = (chartW * scale).toDouble() * (chartH * scale) * 4.0
        if (wantBytes > maxBytes) scale *= sqrt(maxBytes / wantBytes).toFloat()

        val bmp = Bitmap.createBitmap(
            max(1, (chartW * scale).toInt()), max(1, (chartH * scale).toInt()), Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)

        val ink = WidgetTheme.ink(ctx)
        val muted = WidgetTheme.muted(ctx)
        val accent = WidgetTheme.accent(ctx)
        val overC = WidgetTheme.over(ctx)
        val soonC = WidgetTheme.soonGraphic(ctx)

        val regular = face(ctx, R.font.inter_regular, Typeface.SANS_SERIF)
        val semibold = face(ctx, R.font.inter_semibold, Typeface.DEFAULT_BOLD)

        val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 12f; color = ink }
        val axis = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regular; textSize = 10f; color = muted }
        val axisToday = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = semibold; textSize = 10f; color = accent }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Which rows fit. If there are too many tasks, the last row becomes "+N more".
        val rowsFit = ((chartH - AXIS_H) / ROW_H).toInt().coerceAtLeast(1)
        val shown: List<Task>
        val more: Int
        if (tasks.size <= rowsFit) {
            shown = tasks; more = 0
        } else {
            val n = (rowsFit - 1).coerceAtLeast(1)
            shown = tasks.take(n); more = tasks.size - n
        }

        // Time window: from midnight today to the last deadline (or start-by) shown, at least 4 days and at most 14.
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val t0 = cal.timeInMillis
        val days = Gantt.days(Gantt.lastMoment(shown, t0), t0)
        val boundaries = ArrayList<Long>(days + 1)
        boundaries.add(t0)
        repeat(days) { cal.add(Calendar.DAY_OF_MONTH, 1); boundaries.add(cal.timeInMillis) }
        val t1 = boundaries.last()

        val labelW = min(120f, chartW * 0.34f)
        val x0 = labelW + 8f
        val x1 = chartW - 2f
        fun xOf(t: Long): Float = x0 + ((t.coerceIn(t0, t1) - t0).toFloat() / (t1 - t0).toFloat()) * (x1 - x0)

        // Day grid and axis labels.
        val dayW = (x1 - x0) / days
        val every = ceil(26f / dayW).toInt().coerceAtLeast(1)
        val longFmt = SimpleDateFormat("EEE d", Locale.getDefault())
        val shortFmt = SimpleDateFormat("d", Locale.getDefault())
        val fmt = if (dayW * every >= 34f) longFmt else shortFmt
        line.strokeWidth = 1f
        line.color = muted; line.alpha = 55
        for (i in 0..days) {
            val gx = xOf(boundaries[i])
            canvas.drawLine(gx, AXIS_H - 4f, gx, chartH, line)
        }
        for (i in 0 until days step every) {
            val p = if (i == 0) axisToday else axis
            canvas.drawText(fmt.format(Date(boundaries[i])), xOf(boundaries[i]) + 3f, AXIS_H - 8f, p)
        }

        // Rows.
        val bar = RectF()
        shown.forEachIndexed { i, t ->
            val top = AXIS_H + i * ROW_H
            val cy = top + ROW_H / 2f

            // Faint separator under each row.
            line.color = muted; line.alpha = 30
            canvas.drawLine(0f, top + ROW_H, x1, top + ROW_H, line)

            // Task name, cut with "..." if too long.
            val name = TextUtils.ellipsize(t.name, label, labelW, TextUtils.TruncateAt.END).toString()
            val fm = label.fontMetrics
            canvas.drawText(name, 0f, cy - (fm.ascent + fm.descent) / 2f, label)

            val due = t.due
            val openEnded = due == null // a start-by with no deadline: no end, so the bar runs to the right edge
            val start = Gantt.startOf(t)
            val color = when (Gantt.toneOf(t, now)) {
                Gantt.Tone.OVERDUE -> overC
                Gantt.Tone.SOON -> soonC
                Gantt.Tone.NORMAL -> accent
            }

            var xs: Float
            var xe: Float
            if (due != null && due < t0) {
                // Overdue since before today: a short stub at the left edge.
                xs = x0; xe = x0 + MIN_BAR_W
            } else {
                xs = xOf(max(start, t0))
                xe = if (due != null) xOf(min(due, t1)) else x1
                if (xe - xs < MIN_BAR_W) { xe = xs + MIN_BAR_W }
                if (xe > x1) { xe = x1; xs = min(xs, x1 - MIN_BAR_W) }
            }
            bar.set(xs, cy - BAR_H / 2f, xe, cy + BAR_H / 2f)

            // The whole bar, faded. Before the task starts it stays faded all the way.
            fill.color = color; fill.alpha = 85
            canvas.drawRoundRect(bar, 4f, 4f, fill)
            // From the start until now, solid.
            if (Gantt.hasStarted(t, now)) {
                val used = xOf(if (due != null) min(now, due) else now)
                if (used > xs) {
                    canvas.save()
                    canvas.clipRect(xs, top, min(used, xe), top + ROW_H)
                    fill.color = color; fill.alpha = 255
                    canvas.drawRoundRect(bar, 4f, 4f, fill)
                    canvas.restore()
                }
            }
            // No deadline, or the deadline is beyond the right edge: small arrow.
            if (openEnded || (due != null && due > t1)) {
                val arrow = Path().apply {
                    moveTo(x1 - 6f, cy - 4f); lineTo(x1, cy); lineTo(x1 - 6f, cy + 4f); close()
                }
                fill.color = ink; fill.alpha = 200
                canvas.drawPath(arrow, fill)
            }
        }

        if (more > 0 && shown.size < rowsFit) {
            val top = AXIS_H + shown.size * ROW_H
            val fm = axis.fontMetrics
            canvas.drawText("+$more more", 0f, top + ROW_H / 2f - (fm.ascent + fm.descent) / 2f, axis)
        }

        // "Now" line, on top of everything.
        if (now in t0..t1) {
            val nx = xOf(now)
            line.color = ink; line.alpha = 170; line.strokeWidth = 1.5f
            canvas.drawLine(nx, AXIS_H - 4f, nx, chartH, line)
            fill.color = ink; fill.alpha = 220
            canvas.drawCircle(nx, AXIS_H - 4f, 2.5f, fill)
        }
        return bmp
    }

    private fun face(ctx: Context, res: Int, fallback: Typeface): Typeface =
        try { ctx.resources.getFont(res) } catch (e: Exception) { fallback }
}
