package com.interlude.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId

/**
 * Small (2x2) home-screen widget: time used and remaining for one app group. Read-only, opens the app on tap.
 * Shows the first group when several exist.
 */
class AppGroupSmallWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.interlude.app.widget.APP_GROUP_SMALL_REFRESH"
        const val ACTION_MIDNIGHT = "com.interlude.app.widget.APP_GROUP_SMALL_MIDNIGHT"

        private fun midnightIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
            ctx, 25,
            Intent(ctx, AppGroupSmallWidgetProvider::class.java).setAction(ACTION_MIDNIGHT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun scheduleMidnight(ctx: Context) {
            try {
                val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 30_000L
                ctx.getSystemService(AlarmManager::class.java)
                    .setAndAllowWhileIdle(AlarmManager.RTC, next, midnightIntent(ctx))
            } catch (e: Exception) {
                // Best effort.
            }
        }

        private fun cancelMidnight(ctx: Context) {
            try {
                ctx.getSystemService(AlarmManager::class.java).cancel(midnightIntent(ctx))
            } catch (e: Exception) {
                // nothing to cancel
            }
        }

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, AppGroupSmallWidgetProvider::class.java))
            ids.forEach { updateOne(ctx, mgr, it) }
        }

        fun updateOne(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(ctx.packageName, R.layout.widget_app_group_small)
            val ink = WidgetTheme.ink(ctx)
            val muted = WidgetTheme.muted(ctx)
            views.setInt(R.id.w_ag_root, "setBackgroundResource", WidgetTheme.bgRes(ctx))

            try {
                Store.init(ctx); Store.ensureDay()
                val group = Store.state.value.groups.firstOrNull()
                if (group == null) {
                    views.setViewVisibility(R.id.w_ag_name, View.GONE)
                    views.setViewVisibility(R.id.w_ag_bar, View.GONE)
                    views.setViewVisibility(R.id.w_ag_usage, View.GONE)
                    views.setViewVisibility(R.id.w_ag_empty, View.VISIBLE)
                    views.setTextViewText(R.id.w_ag_empty, ctx.getString(R.string.widget_app_group_small_empty))
                    views.setTextColor(R.id.w_ag_empty, muted)
                } else {
                    views.setViewVisibility(R.id.w_ag_empty, View.GONE)
                    views.setViewVisibility(R.id.w_ag_name, View.VISIBLE)
                    views.setViewVisibility(R.id.w_ag_bar, View.VISIBLE)
                    views.setViewVisibility(R.id.w_ag_usage, View.VISIBLE)
                    views.setTextViewText(R.id.w_ag_name, group.name)
                    views.setTextColor(R.id.w_ag_name, ink)
                    val frac = DashboardModel.usedFraction(group)
                    val progress = ((frac ?: 0f) * 100f).toInt().coerceIn(0, 100)
                    views.setProgressBar(R.id.w_ag_bar, 100, progress, false)
                    val usedMin = group.usedSec / 60
                    val text = if (group.limitMin != null) {
                        "${usedMin} / ${group.limitMin} min"
                    } else {
                        "$usedMin min used"
                    }
                    views.setTextViewText(R.id.w_ag_usage, if (group.isOver) "Over \u00B7 $text" else text)
                    views.setTextColor(R.id.w_ag_usage, if (group.isOver) WidgetTheme.over(ctx) else muted)
                }
            } catch (e: Exception) {
                views.setViewVisibility(R.id.w_ag_empty, View.VISIBLE)
                views.setTextViewText(R.id.w_ag_empty, ctx.getString(R.string.widget_app_group_small_empty))
                views.setTextColor(R.id.w_ag_empty, muted)
            }

            val openApp = PendingIntent.getActivity(
                ctx, 23,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_ag_root, openApp)

            val refresh = PendingIntent.getBroadcast(
                ctx, 24,
                Intent(ctx, AppGroupSmallWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            // refresh on name tap too
            views.setOnClickPendingIntent(R.id.w_ag_name, refresh)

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