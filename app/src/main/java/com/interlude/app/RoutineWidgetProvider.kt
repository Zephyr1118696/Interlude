package com.interlude.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Home-screen widget: one row per routine task, the last 7 days as circles (today on the right),
 * the routine streak in the header, and tap-to-tick on today's circle.
 * The rows are built by [RoutineRemoteViewsService], since a widget can't use Compose.
 */
class RoutineWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.interlude.app.widget.ROUTINE_TOGGLE"
        const val ACTION_REFRESH = "com.interlude.app.widget.ROUTINE_REFRESH"
        const val ACTION_MIDNIGHT = "com.interlude.app.widget.ROUTINE_MIDNIGHT"
        const val EXTRA_TASK_ID = "task_id"

        /** The seven day columns, oldest first. The last one is today. */
        val DAY_LABELS = intArrayOf(
            R.id.w_rt_d0, R.id.w_rt_d1, R.id.w_rt_d2, R.id.w_rt_d3, R.id.w_rt_d4, R.id.w_rt_d5, R.id.w_rt_d6
        )

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, RoutineWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_rt_list)
                ids.forEach { updateOne(ctx, mgr, it) }
            }
        }

        fun updateOne(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
            Store.init(ctx); Store.ensureDay()
            val views = RemoteViews(ctx.packageName, R.layout.widget_routine)
            val st = Store.state.value
            val today = Routine.today()
            // Today's progress counts the habits that come up today.
            val routines = Routine.dueToday(st.tasks, today)
            val current = Routine.streak(st.tasks, today, st.routineSince)
            val best = maxOf(st.routineBest, current)

            val ink = WidgetTheme.ink(ctx)
            val muted = WidgetTheme.muted(ctx)
            views.setInt(R.id.w_rt_root, "setBackgroundResource", WidgetTheme.bgRes(ctx))
            views.setTextColor(R.id.w_rt_title, ink)
            views.setTextColor(R.id.w_rt_streak, ink)
            views.setTextColor(R.id.w_rt_today_label, muted)
            views.setTextColor(R.id.w_rt_today, ink)
            views.setTextColor(R.id.w_rt_empty, muted)
            views.setInt(R.id.w_rt_flame, "setColorFilter", WidgetTheme.accent(ctx))

            views.setTextViewText(R.id.w_rt_streak, "$current day streak \u00B7 Best $best")
            views.setTextViewText(R.id.w_rt_today, if (routines.isEmpty()) "" else "${routines.count { it.done }} of ${routines.size}")

            // Weekday labels, oldest on the left. Today (last) is bold in the layout.
            for (i in 0 until Routine.DAYS) {
                val day = LocalDate.ofEpochDay(today - (Routine.DAYS - 1) + i)
                views.setTextViewText(DAY_LABELS[i], day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                views.setTextColor(DAY_LABELS[i], if (i == Routine.DAYS - 1) ink else muted)
            }
            // The weekday labels belong to the rows, so they show whenever the widget has any habit rows,
            // even on a day when none of them comes up.
            val hasRows = st.tasks.any { Routine.tracked(it) }
            val showGrid = if (hasRows) View.VISIBLE else View.GONE
            views.setViewVisibility(R.id.w_rt_days, showGrid)

            val adapter = Intent(ctx, RoutineRemoteViewsService::class.java)
            adapter.data = Uri.parse("interlude://routine/$widgetId")
            views.setRemoteAdapter(R.id.w_rt_list, adapter)
            views.setEmptyView(R.id.w_rt_list, R.id.w_rt_empty)

            // Today's circle ticks that task. Each row fills in its task id (see the factory).
            val toggleTemplate = PendingIntent.getBroadcast(
                ctx, 10,
                Intent(ctx, RoutineWidgetProvider::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.w_rt_list, toggleTemplate)

            val refresh = PendingIntent.getBroadcast(
                ctx, 11,
                Intent(ctx, RoutineWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_rt_refresh, refresh)

            val openApp = PendingIntent.getActivity(
                ctx, 12,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_rt_head, openApp)
            views.setOnClickPendingIntent(R.id.w_rt_empty, openApp)

            mgr.updateAppWidget(widgetId, views)
        }

        private fun midnightIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
            ctx, 13,
            Intent(ctx, RoutineWidgetProvider::class.java).setAction(ACTION_MIDNIGHT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        /**
         * Wakes the widget just after midnight so the week moves on by a day and routine tasks reset,
         * even if nobody opens the app. Not an exact alarm, so it needs no special permission and may
         * run a few minutes late. Alarms are lost on reboot, but the widget host sends onUpdate then.
         */
        fun scheduleMidnight(ctx: Context) {
            try {
                val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 30_000L
                ctx.getSystemService(AlarmManager::class.java)
                    .setAndAllowWhileIdle(AlarmManager.RTC, next, midnightIntent(ctx))
            } catch (e: Exception) {
                // Best effort. The 30-minute refresh and opening the app still move the week.
            }
        }

        private fun cancelMidnight(ctx: Context) {
            try {
                ctx.getSystemService(AlarmManager::class.java).cancel(midnightIntent(ctx))
            } catch (e: Exception) {
                // nothing to cancel
            }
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

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        Store.init(ctx); Store.ensureDay()
        when (intent.action) {
            ACTION_TOGGLE -> {
                val id = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                // Only routine tasks can be ticked from this widget.
                if (Store.state.value.tasks.any { it.id == id && Routine.tracked(it) && Schedule.occursOn(it, Routine.today()) }) {
                    Store.toggleTask(ctx, id)
                }
                updateAll(ctx)
            }
            ACTION_REFRESH -> {
                Store.ensureDay()
                updateAll(ctx)
            }
            ACTION_MIDNIGHT -> {
                Store.ensureDay() // resets routine tasks and refreshes every widget when the day changed
                updateAll(ctx)
                scheduleMidnight(ctx)
            }
        }
    }
}
