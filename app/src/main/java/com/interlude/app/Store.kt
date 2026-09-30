package com.interlude.app

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Single source of truth for everything the app remembers.
 * The UI observes [state]; the accessibility service and reminder receivers call the functions below.
 */
object Store {
    private const val PREFS = "interlude_state"
    private const val KEY = "state_v1"

    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        appContext = ctx.applicationContext
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        val raw = p.getString(KEY, null)
        val loaded = if (raw != null) runCatching { stateFromJson(JSONObject(raw)) }.getOrNull() else null
        _state.value = loaded ?: AppState(dayKey = LocalDate.now().toString())
        ensureDay()
    }

    /** Write the current state to disk. Usage ticks skip this and call it every few seconds instead. */
    fun flush() {
        prefs?.edit()?.putString(KEY, stateToJson(_state.value).toString())?.apply()
    }

    private var appContext: Context? = null

    private fun change(persist: Boolean = true, f: (AppState) -> AppState) {
        _state.update(f)
        if (persist) flush()
    }

    /** Tasks changed, so tell both widgets to redraw. Cheap to call; no-ops if no widget is placed. */
    private fun pokeWidgets() {
        val ctx = appContext ?: return
        try {
            TodoWidgetProvider.updateAll(ctx)
            CalendarWidgetProvider.updateAll(ctx)
        } catch (e: Exception) {
            // widgets are optional; never let this break the app
        }
    }

    /* ---------- Lookups ---------- */

    fun groupOf(pkg: String): Group? = _state.value.groups.firstOrNull { pkg in it.apps }
    fun groupById(id: Long): Group? = _state.value.groups.firstOrNull { it.id == id }
    fun taskById(id: Long): Task? = _state.value.tasks.firstOrNull { it.id == id }
    fun isFrozen(): Boolean = _state.value.freezeUntil > System.currentTimeMillis()

    /* ---------- New day: streak, usage and routine tasks reset ---------- */

    fun ensureDay() {
        val today = LocalDate.now()
        val s = _state.value
        if (s.dayKey == today.toString()) return
        var d = runCatching { LocalDate.parse(s.dayKey) }.getOrNull()
        if (d == null || d.isAfter(today)) {
            change { it.copy(dayKey = today.toString()) }
            return
        }
        var streak = s.streak
        var tasks = s.tasks
        var groups = s.groups
        val hist = streak.history.toMutableList()
        var guard = 0
        while (d!!.isBefore(today) && guard++ < 30) {
            val ok = !streak.brokenToday
            hist.add(DayRec(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), ok))
            var current = streak.current
            var best = streak.best
            if (ok) {
                current += 1
                best = maxOf(best, current)
            }
            streak = streak.copy(current = current, best = best, brokenToday = false, reason = "")
            groups = groups.map { it.copy(usedSec = 0L, overOpens = 0) }
            tasks = tasks
                .map { if (it.cat == Cat.ROUTINE) it.copy(done = false) else it }
                .filter { !(it.done && it.cat != Cat.ROUTINE) }
            d = d.plusDays(1)
        }
        streak = streak.copy(history = hist.takeLast(7))
        change {
            it.copy(
                streak = streak, tasks = tasks, groups = groups,
                pauses = 0, closed = 0, dayKey = today.toString()
            )
        }
    }

    /* ---------- Tasks ---------- */

    fun computeRemind(due: Long?, remindMin: Int?, now: Long): Long? {
        if (due == null || remindMin == null) return null
        var r = due - remindMin * MIN_MS
        if (r <= now) r = due
        return if (r > now) r else null
    }

    fun addTask(ctx: Context, name: String, cat: Cat, due: Long?, remindMin: Int?) {
        val now = System.currentTimeMillis()
        var created: Task? = null
        change { s ->
            val hasDue = cat == Cat.IMPORTANT && due != null
            val t = Task(
                id = s.nextId,
                name = name,
                cat = cat,
                due = if (hasDue) due else null,
                remindMin = if (hasDue) remindMin else null,
                remindAt = if (hasDue) computeRemind(due, remindMin, now) else null,
                start = now
            )
            created = t
            s.copy(tasks = s.tasks + t, nextId = s.nextId + 1)
        }
        created?.let { Reminders.schedule(ctx, it) }
        pokeWidgets()
    }

    fun toggleTask(ctx: Context, id: Long) {
        change { s -> s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(done = !it.done) else it }) }
        taskById(id)?.let { Reminders.schedule(ctx, it); if (it.done) Reminders.dismiss(ctx, id) }
        pokeWidgets()
    }

    fun setDone(ctx: Context, id: Long, done: Boolean) {
        change { s -> s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(done = done) else it }) }
        taskById(id)?.let { Reminders.schedule(ctx, it) }
        if (done) Reminders.dismiss(ctx, id)
        pokeWidgets()
    }

    fun removeTask(ctx: Context, id: Long) {
        change { s -> s.copy(tasks = s.tasks.filter { it.id != id }) }
        Reminders.cancel(ctx, id)
        Reminders.dismiss(ctx, id)
        pokeWidgets()
    }

    fun setDeadline(ctx: Context, id: Long, due: Long?, remindMin: Int?) {
        val now = System.currentTimeMillis()
        change { s ->
            s.copy(tasks = s.tasks.map {
                if (it.id == id) it.copy(
                    due = due,
                    remindMin = if (due != null) remindMin else null,
                    remindAt = computeRemind(due, remindMin, now),
                    reminded = false
                ) else it
            })
        }
        Reminders.dismiss(ctx, id)
        val t = taskById(id)
        if (t != null) Reminders.schedule(ctx, t) else Reminders.cancel(ctx, id)
        pokeWidgets()
    }

    fun markReminded(id: Long) {
        change { s -> s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(reminded = true) else it }) }
    }

    fun snooze(ctx: Context, id: Long, min: Int) {
        val at = System.currentTimeMillis() + min * MIN_MS
        change { s ->
            s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(remindAt = at, reminded = false) else it })
        }
        taskById(id)?.let { Reminders.schedule(ctx, it) }
    }

    /* ---------- Groups and usage ---------- */

    fun addGroup(name: String, apps: List<String>) {
        change { s ->
            s.copy(
                groups = s.groups + Group(id = s.nextId, name = name, apps = apps, limitMin = 60),
                nextId = s.nextId + 1
            )
        }
    }

    fun updateGroup(id: Long, name: String, apps: List<String>) {
        change { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(name = name, apps = apps) else it }) }
    }

    fun deleteGroup(id: Long) {
        change { s -> s.copy(groups = s.groups.filter { it.id != id }) }
    }

    fun setLimit(id: Long, limitMin: Int?) {
        change { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(limitMin = limitMin) else it }) }
    }

    /** Called once a second while you use a guarded app. Saved to disk by [flush]. */
    fun addUsage(id: Long, sec: Long) {
        change(persist = false) { s ->
            s.copy(groups = s.groups.map { if (it.id == id) it.copy(usedSec = it.usedSec + sec) else it })
        }
    }

    fun setUsed(id: Long, sec: Long) {
        change { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(usedSec = sec) else it }) }
    }

    fun markOver(id: Long) {
        change { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(overOpens = it.overOpens + 1) else it }) }
    }

    /* ---------- Streak, freeze, counters ---------- */

    fun breakStreak(reason: String) {
        change { s ->
            if (s.streak.brokenToday) s
            else s.copy(streak = s.streak.copy(current = 0, brokenToday = true, reason = reason))
        }
    }

    fun freeze(mins: Int) {
        change { it.copy(freezeUntil = System.currentTimeMillis() + mins * MIN_MS) }
        breakStreak("You froze interruptions")
    }

    fun unfreeze() {
        change { it.copy(freezeUntil = 0L) }
    }

    fun countPause() {
        change { it.copy(pauses = it.pauses + 1) }
    }

    fun countClosed() {
        change { it.copy(closed = it.closed + 1) }
    }

    /* ---------- Settings ---------- */

    fun setConsent(v: Boolean) {
        change { it.copy(consent = v) }
    }

    fun setSupporter(v: Boolean) {
        change { it.copy(supporter = v) }
    }

    fun setSettings(f: (Settings) -> Settings) {
        change { it.copy(settings = f(it.settings)) }
    }

    fun clearAll(ctx: Context) {
        _state.value.tasks.forEach { Reminders.cancel(ctx, it.id); Reminders.dismiss(ctx, it.id) }
        _state.value = AppState(dayKey = LocalDate.now().toString())
        flush()
        pokeWidgets()
    }
}
