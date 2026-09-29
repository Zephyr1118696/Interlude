package com.interlude.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: an agenda of upcoming deadlines from important tasks. Read-only, opens the app on tap. */
class CalendarWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.interlude.app.widget.CAL_REFRESH"

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(android.content.ComponentName(ctx, CalendarWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_cal_list)
                ids.forEach { updateOne(ctx, mgr, it) }
            }
        }

        fun updateOne(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(ctx.packageName, R.layout.widget_calendar)
            val intent = Intent(ctx, CalendarRemoteViewsService::class.java)
            intent.data = android.net.Uri.parse("interlude://cal/$widgetId")
            views.setRemoteAdapter(R.id.w_cal_list, intent)
            views.setEmptyView(R.id.w_cal_list, R.id.w_cal_empty)
            views.setInt(R.id.w_cal_root, "setBackgroundResource", WidgetTheme.bgRes(ctx))
            views.setTextColor(R.id.w_cal_title, WidgetTheme.ink(ctx))
            views.setTextColor(R.id.w_cal_empty, WidgetTheme.muted(ctx))

            val openApp = PendingIntent.getActivity(
                ctx, 4,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_cal_title, openApp)
            val itemTemplate = PendingIntent.getActivity(
                ctx, 5,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.w_cal_list, itemTemplate)

            val refresh = PendingIntent.getBroadcast(
                ctx, 6,
                Intent(ctx, CalendarWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_cal_refresh, refresh)

            mgr.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        Store.init(ctx)
        ids.forEach { updateOne(ctx, mgr, it) }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        super.onReceive(ctx, intent)
        Store.init(ctx)
        if (intent.action == ACTION_REFRESH) updateAll(ctx)
    }
}
