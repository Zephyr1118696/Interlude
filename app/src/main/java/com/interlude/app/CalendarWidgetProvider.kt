package com.interlude.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId

/**
 * Home-screen widget: a Gantt chart of upcoming deadlines from important tasks. Read-only, opens the app on tap.
 * The chart is drawn by [GanttRenderer] as a bitmap, because widgets cannot draw custom shapes.
 */
class CalendarWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.interlude.app.widget.CAL_REFRESH"
        const val ACTION_MIDNIGHT = "com.interlude.app.widget.CAL_MIDNIGHT"

        private fun midnightIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
            ctx, 14,
            Intent(ctx, CalendarWidgetProvider::class.java).setAction(ACTION_MIDNIGHT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        /**
         * Wakes the widget just after midnight so the deadline chart starts from today even if nobody opens the app.
         * Not an exact alarm (no special permission), so it may run a few minutes late.
         */
        fun scheduleMidnight(ctx: Context) {
            try {
                val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 30_000L
                ctx.getSystemService(AlarmManager::class.java)
                    .setAndAllowWhileIdle(AlarmManager.RTC, next, midnightIntent(ctx))
            } catch (e: Exception) {
                // Best effort. Tapping refresh or opening the app still moves the chart.
            }
        }

        private fun cancelMidnight(ctx: Context) {
            try {
                ctx.getSystemService(AlarmManager::class.java).cancel(midnightIntent(ctx))
            } catch (e: Exception) {
                // nothing to cancel
            }
        }

        /** Space the chart cannot use: the widget's own padding and the title row, in dp. */
        private const val PAD_W = 24f
        private const val PAD_H = 24f + 36f + 4f

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, CalendarWidgetProvider::class.java))
            ids.forEach { updateOne(ctx, mgr, it) }
        }

        /** The chart area in dp, from the size the launcher reports for this widget. */
        private fun chartSizeDp(ctx: Context, mgr: AppWidgetManager, id: Int): Pair<Float, Float> {
            val o = mgr.getAppWidgetOptions(id)
            val land = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            var w = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            var h = o.getInt(if (land) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            if (w <= 0) w = 250
            if (h <= 0) h = 200
            return Pair((w - PAD_W).coerceAtLeast(120f), (h - PAD_H).coerceAtLeast(60f))
        }

        fun updateOne(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(ctx.packageName, R.layout.widget_calendar)
            views.setInt(R.id.w_cal_root, "setBackgroundResource", WidgetTheme.bgRes(ctx))
            views.setTextColor(R.id.w_cal_title, WidgetTheme.ink(ctx))
            views.setTextColor(R.id.w_cal_empty, WidgetTheme.muted(ctx))

            val now = System.currentTimeMillis()
            // Never let a bad read or a drawing error break the widget: fall back to the empty message.
            val tasks = try {
                Store.init(ctx); Store.ensureDay()
                Gantt.onChart(Store.state.value.tasks)
            } catch (e: Exception) {
                emptyList()
            }
            val bitmap = if (tasks.isEmpty()) null else try {
                val (w, h) = chartSizeDp(ctx, mgr, widgetId)
                GanttRenderer.render(ctx, tasks, w, h, now)
            } catch (e: Throwable) {
                null
            }

            if (bitmap != null) {
                views.setImageViewBitmap(R.id.w_cal_chart, bitmap)
                val first = tasks.first()
                val next = if (first.due != null) dueLabel(first, now) else Schedule.startLine(first, now)
                views.setContentDescription(
                    R.id.w_cal_chart,
                    "Task timeline. ${tasks.size} on the chart. Next: ${first.name}, $next."
                )
                views.setViewVisibility(R.id.w_cal_chart, View.VISIBLE)
                views.setViewVisibility(R.id.w_cal_empty, View.GONE)
            } else {
                views.setViewVisibility(R.id.w_cal_chart, View.GONE)
                views.setViewVisibility(R.id.w_cal_empty, View.VISIBLE)
            }

            val openApp = PendingIntent.getActivity(
                ctx, 4,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_cal_title, openApp)
            views.setOnClickPendingIntent(R.id.w_cal_chart, openApp)
            views.setOnClickPendingIntent(R.id.w_cal_empty, openApp)

            val refresh = PendingIntent.getBroadcast(
                ctx, 6,
                Intent(ctx, CalendarWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_cal_refresh, refresh)

            mgr.updateAppWidget(widgetId, views)
        }
    }

    override fun onEnabled(ctx: Context) {
        scheduleMidnight(ctx)
    }

    override fun onDisabled(ctx: Context) {
        cancelMidnight(ctx)
    }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        Store.init(ctx); Store.ensureDay()
        ids.forEach { updateOne(ctx, mgr, it) }
        scheduleMidnight(ctx)
    }

    /** The user resized the widget: redraw the chart at the new size. */
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, widgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(ctx, mgr, widgetId, newOptions)
        updateOne(ctx, mgr, widgetId)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        Store.init(ctx); Store.ensureDay()
        when (intent.action) {
            ACTION_REFRESH -> updateAll(ctx)
            ACTION_MIDNIGHT -> {
                updateAll(ctx)
                scheduleMidnight(ctx)
            }
        }
    }
}
