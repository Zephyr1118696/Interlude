package com.interlude.app

import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** Builds the scrollable rows for the to-do widget. Runs in the widget host's process, not the app's. */
class TodoRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = TodoFactory(applicationContext)
}

private class TodoFactory(private val ctx: android.content.Context) : RemoteViewsService.RemoteViewsFactory {
    private var items: List<Task> = emptyList()

    override fun onCreate() {}
    override fun onDataSetChanged() {
        Store.init(ctx); Store.ensureDay()
        val order = compareBy<Task>({ it.cat.order }, { it.due ?: Long.MAX_VALUE }, { it.id })
        val now = System.currentTimeMillis()
        // Routines that don't come up today are left off the list.
        items = Store.state.value.tasks.filter { !it.done && Schedule.listedToday(it, now) }.sortedWith(order)
    }
    override fun onDestroy() {}
    override fun getCount(): Int = items.size
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
    override fun getLoadingView(): RemoteViews? = null

    override fun getViewAt(position: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_todo_item)
        val t = items.getOrNull(position) ?: return v
        v.setInt(R.id.w_item_root, "setBackgroundResource", WidgetTheme.rowRes(ctx))
        v.setTextViewText(R.id.w_item_name, t.name)
        v.setImageViewResource(R.id.w_item_check, R.drawable.ic_check_ring)
        v.setTextViewText(R.id.w_item_cat, t.cat.label)
        v.setTextColor(R.id.w_item_cat, WidgetTheme.muted(ctx))
        v.setTextColor(R.id.w_item_name, WidgetTheme.ink(ctx))
        v.setInt(R.id.w_item_check, "setColorFilter", if (t.cat == Cat.IMPORTANT) WidgetTheme.accent(ctx) else WidgetTheme.muted(ctx))

        // Each row fills in the task id, so the shared toggle PendingIntent knows which task was tapped.
        val fillIn = android.content.Intent().putExtra(TodoWidgetProvider.EXTRA_TASK_ID, t.id)
        v.setOnClickFillInIntent(R.id.w_item_check, fillIn)
        v.setOnClickFillInIntent(R.id.w_item_name, fillIn)
        return v
    }
}
