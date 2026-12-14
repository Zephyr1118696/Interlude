package com.interlude.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * Home-screen widget: today's unfinished tasks (all categories) with tap-to-check boxes.
 * The list itself is drawn by [TodoRemoteViewsService], since a widget can't use Compose.
 */
class TodoWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.interlude.app.widget.TODO_TOGGLE"
        const val ACTION_REFRESH = "com.interlude.app.widget.TODO_REFRESH"
        const val ACTION_MIDNIGHT = "com.interlude.app.widget.TODO_MIDNIGHT"
        const val EXTRA_TASK_ID = "task_id"

        fun scheduleMidnight(ctx: Context) =
            Widgets.scheduleMidnight(ctx, TodoWidgetProvider::class.java, ACTION_MIDNIGHT, 26)

        private fun cancelMidnight(ctx: Context) =
            Widgets.cancelMidnight(ctx, TodoWidgetProvider::class.java, ACTION_MIDNIGHT, 26)

        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(android.content.ComponentName(ctx, TodoWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_todo_list)
                ids.forEach { updateOne(ctx, mgr, it) }
            }
        }

        fun updateOne(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
            Store.init(ctx); Store.ensureDay()
            val views = RemoteViews(ctx.packageName, R.layout.widget_todo)
            val st = Store.state.value
            val now = System.currentTimeMillis()
            val unfinished = st.tasks.count { !it.done && Schedule.listedToday(it, now) }

            val intent = Intent(ctx, TodoRemoteViewsService::class.java)
            intent.data = android.net.Uri.parse("interlude://todo/$widgetId")
            views.setRemoteAdapter(R.id.w_todo_list, intent)
            views.setEmptyView(R.id.w_todo_list, R.id.w_todo_empty)
            views.setTextViewText(R.id.w_todo_count, unfinished.toString())
            views.setInt(R.id.w_todo_root, "setBackgroundResource", WidgetTheme.bgRes(ctx))
            views.setTextColor(R.id.w_todo_title, WidgetTheme.ink(ctx))
            views.setTextColor(R.id.w_todo_count, WidgetTheme.muted(ctx))
            views.setTextColor(R.id.w_todo_empty, WidgetTheme.muted(ctx))

            // Tapping a row toggles that task (handled by the PendingIntentTemplate + fillInIntent per row).
            val toggleTemplate = PendingIntent.getBroadcast(
                ctx, 0,
                Intent(ctx, TodoWidgetProvider::class.java).setAction(ACTION_TOGGLE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.w_todo_list, toggleTemplate)

            val refresh = PendingIntent.getBroadcast(
                ctx, 1,
                Intent(ctx, TodoWidgetProvider::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_todo_refresh, refresh)

            val openApp = PendingIntent.getActivity(
                ctx, 2,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_todo_add, openApp)
            views.setOnClickPendingIntent(R.id.w_todo_title, openApp)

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
            ACTION_TOGGLE -> {
                val id = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                if (id >= 0) Store.toggleTask(ctx, id) // redraws every widget
            }
            ACTION_REFRESH -> updateAll(ctx)
            ACTION_MIDNIGHT -> {
                Store.ensureDay()
                updateAll(ctx)
                scheduleMidnight(ctx)
            }
        }
    }
}
