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
 * Small (2x2) home-screen widget, "App usage": a ring showing how much of today's limit is used, with the time left
 * in the middle. Read-only, opens the app on tap. It shows the group you chose when you added the widget
 * (see [AppGroupWidgetConfigureActivity]), falling back to the one closest to its limit if that group is gone,
 * and a "+N" for the rest. See [UsageWidgetModel].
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

            fun showEmpty() {
                views.setViewVisibility(R.id.w_ag_name, View.GONE)
                views.setViewVisibility(R.id.w_ag_more, View.GONE)
                views.setViewVisibility(R.id.w_ag_ring_box, View.GONE)
                views.setViewVisibility(R.id.w_ag_usage, View.GONE)
                views.setViewVisibility(R.id.w_ag_empty, View.VISIBLE)
                views.setTextViewText(R.id.w_ag_empty, ctx.getString(R.string.widget_app_group_small_empty))
                views.setTextColor(R.id.w_ag_empty, muted)
                views.setContentDescription(R.id.w_ag_root, ctx.getString(R.string.widget_app_group_small_empty))
            }

            try {
                Store.init(ctx); Store.ensureDay()
                val st = Store.state.value
                val group = UsageWidgetModel.shownGroup(st.groups, Store.widgetGroup(widgetId))
                if (group == null) {
                    showEmpty()
                } else {
                    val m = UsageWidgetModel.of(group, st.groups.size)
                    views.setViewVisibility(R.id.w_ag_empty, View.GONE)
                    views.setViewVisibility(R.id.w_ag_name, View.VISIBLE)
                    views.setViewVisibility(R.id.w_ag_ring_box, View.VISIBLE)
                    views.setViewVisibility(R.id.w_ag_usage, View.VISIBLE)

                    views.setTextViewText(R.id.w_ag_name, m.name)
                    views.setTextColor(R.id.w_ag_name, ink)
                    if (m.more > 0) {
                        views.setViewVisibility(R.id.w_ag_more, View.VISIBLE)
                        views.setTextViewText(R.id.w_ag_more, "+${m.more}")
                        views.setTextColor(R.id.w_ag_more, muted)
                    } else {
                        views.setViewVisibility(R.id.w_ag_more, View.GONE)
                    }

                    views.setImageViewBitmap(R.id.w_ag_ring, UsageRingRenderer.render(ctx, m))
                    // Amber as you get close, red once you are over; otherwise plain text colour.
                    val bigColor = when (m.kind) {
                        UsageWidgetModel.Kind.OVER -> WidgetTheme.over(ctx)
                        UsageWidgetModel.Kind.WARN -> WidgetTheme.soonText(ctx)
                        else -> ink
                    }
                    views.setTextViewText(R.id.w_ag_big, m.big)
                    views.setTextColor(R.id.w_ag_big, bigColor)
                    views.setTextViewText(R.id.w_ag_small, m.small)
                    views.setTextColor(R.id.w_ag_small, muted)
                    views.setTextViewText(R.id.w_ag_usage, m.caption)
                    views.setTextColor(R.id.w_ag_usage, muted)
                    views.setContentDescription(R.id.w_ag_root, m.description)
                }
            } catch (e: Exception) {
                showEmpty()
            }

            val openApp = PendingIntent.getActivity(
                ctx, 23,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_ag_root, openApp)

            mgr.updateAppWidget(widgetId, views)
        }
    }

    override fun onEnabled(ctx: Context) {
        scheduleMidnight(ctx)
    }

    override fun onDisabled(ctx: Context) {
        cancelMidnight(ctx)
    }

    override fun onDeleted(ctx: Context, ids: IntArray) {
        // The home screen hands out widget ids again, so a leftover choice would land on the next widget.
        Store.init(ctx)
        ids.forEach { Store.clearWidgetGroup(it) }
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