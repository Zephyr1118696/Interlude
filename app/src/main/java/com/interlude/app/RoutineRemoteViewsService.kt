package com.interlude.app

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** Builds the rows of the Routines widget: one routine task per row, seven day circles, and a weekly score. */
class RoutineRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = RoutineFactory(applicationContext)
}

private class RoutineFactory(private val ctx: Context) : RemoteViewsService.RemoteViewsFactory {
    private var items: List<Task> = emptyList()
    private var today = 0L
    private var since = 0L

    private val cells = intArrayOf(
        R.id.w_rt_c0, R.id.w_rt_c1, R.id.w_rt_c2, R.id.w_rt_c3, R.id.w_rt_c4, R.id.w_rt_c5, R.id.w_rt_c6
    )

    override fun onCreate() {}
    override fun onDataSetChanged() {
        // Never let an exception escape: the host would keep the list stuck on "loading".
        try {
            Store.init(ctx); Store.ensureDay()
            val st = Store.state.value
            today = Routine.today()
            since = if (st.routineSince == 0L) today else st.routineSince
            // Habits only: routines that repeat. A routine that doesn't repeat stays in the Tasks tab.
            items = st.tasks.filter { Routine.tracked(it) }.sortedBy { it.id }
        } catch (e: Exception) {
            items = emptyList()
        }
    }
    override fun onDestroy() {}
    override fun getCount(): Int = items.size
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
    override fun getLoadingView(): RemoteViews? = null

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    override fun getViewAt(position: Int): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_routine_item)
        // The list can change between getCount() and getViewAt(): return an empty row instead of crashing.
        val t = items.getOrNull(position) ?: return v

        val ink = WidgetTheme.ink(ctx)
        val muted = WidgetTheme.muted(ctx)
        val accent = WidgetTheme.accent(ctx)

        v.setTextViewText(R.id.w_rt_name, t.name)
        v.setTextColor(R.id.w_rt_name, ink)

        for (i in 0 until Routine.DAYS) {
            val day = today - (Routine.DAYS - 1) + i
            val (res, color) = when (Routine.cell(t, day, today, since)) {
                Routine.Cell.DONE -> R.drawable.routine_done to accent
                Routine.Cell.OPEN -> R.drawable.routine_open to accent
                Routine.Cell.MISSED -> R.drawable.routine_missed to withAlpha(muted, 0x99)
                Routine.Cell.BLANK -> R.drawable.routine_blank to withAlpha(muted, 0x66)
            }
            v.setImageViewResource(cells[i], res)
            v.setInt(cells[i], "setColorFilter", color)
        }

        val score = Routine.score(t, today, since)
        v.setTextViewText(R.id.w_rt_score, if (score.days == 0) "" else "${score.done}/${score.days}")
        v.setTextColor(R.id.w_rt_score, if (score.days > 0 && score.done == score.days) ink else muted)

        // Only today's circle (the last one) is tappable. It carries the task id to the shared toggle intent.
        val todayCell = cells[Routine.DAYS - 1]
        if (Schedule.occursOn(t, today)) {
            v.setOnClickFillInIntent(todayCell, Intent().putExtra(RoutineWidgetProvider.EXTRA_TASK_ID, t.id))
            v.setContentDescription(
                todayCell,
                if (t.done) "${t.name}: done today. Tap to undo." else "${t.name}: not done today. Tap to tick."
            )
        } else {
            // A day this routine doesn't come up on: nothing to tick.
            v.setContentDescription(todayCell, "${t.name}: not today.")
        }
        return v
    }
}
