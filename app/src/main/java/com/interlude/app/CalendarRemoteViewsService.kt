package com.interlude.app

import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

class CalendarRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = CalFactory(applicationContext)
}

private class CalFactory(private val ctx: android.content.Context) : RemoteViewsService.RemoteViewsFactory {
    private var items: List<Task> = emptyList()

    override fun onCreate() {}
    override fun onDataSetChanged() {
        // Never let an exception escape: the widget host would keep the list stuck on "loading".
        items = try {
            Store.init(ctx); Store.ensureDay()
            Store.state.value.tasks
                .filter { it.cat == Cat.IMPORTANT && !it.done && it.due != null }
                .sortedBy { it.due }
                .take(15)
        } catch (e: Exception) {
            emptyList()
        }
    }
    override fun onDestroy() {}
    override fun getCount(): Int = items.size
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
    override fun getLoadingView(): RemoteViews? = null

    override fun getViewAt(position: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_calendar_item)
        // The list can change between getCount() and getViewAt(); return an empty row instead of crashing.
        val t = items.getOrNull(position) ?: return v
        v.setInt(R.id.w_cal_item_root, "setBackgroundResource", WidgetTheme.rowRes(ctx))
        v.setInt(R.id.w_cal_bar, "setColorFilter", WidgetTheme.accent(ctx))
        v.setTextViewText(R.id.w_cal_name, t.name)
        v.setTextViewText(R.id.w_cal_when, dueLabel(t, System.currentTimeMillis()))
        v.setTextColor(R.id.w_cal_name, WidgetTheme.ink(ctx))
        val diff = (t.due ?: 0L) - System.currentTimeMillis()
        val whenColor = if (diff < 0) WidgetTheme.over(ctx) else if (diff < HOUR_MS) WidgetTheme.soonText(ctx) else WidgetTheme.muted(ctx)
        v.setTextColor(R.id.w_cal_when, whenColor)
        return v
    }
}
