package com.interlude.app

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.time.LocalDate

/**
 * Single source of truth for everything the app remembers.
 * The UI observes [state]; the accessibility service and reminder receivers call the functions below.
 */
object Store {
    private const val PREFS = "interlude_state"
    private const val KEY = "state_v1"
    /** The last save that loaded cleanly. Used to recover when the main save cannot be read. */
    private const val KEY_BACKUP = "state_v1_backup"
    /** The original text of a save that was unreadable or had records dropped. Kept so nothing is lost for good. */
    private const val KEY_DAMAGED = "state_v1_damaged"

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
        var dropped = 0
        val loaded = if (raw != null) {
            runCatching { stateFromJson(JSONObject(raw)) { dropped += it } }.getOrNull()
        } else null
        val edit = p.edit()
        // Keep the original text of a damaged save (unreadable, or with single records dropped).
        if (raw != null && (loaded == null || dropped > 0)) edit.putString(KEY_DAMAGED, raw)
        val start: AppState
        if (loaded == null) {
            // The main save is missing or unreadable: go back to the last save that loaded cleanly.
            val backup = p.getString(KEY_BACKUP, null)
            start = backup?.let { runCatching { stateFromJson(JSONObject(it)) }.getOrNull() }
                ?: AppState(dayKey = LocalDate.now().toString())
        } else {
            start = loaded
            // Only a clean load becomes the new "last good" copy.
            if (raw != null && dropped == 0) edit.putString(KEY_BACKUP, raw)
        }
        edit.apply()
        _state.value = start
        ensureDay()
        startRoutineTracking()
    }

    /**
     * Runs on every start. Marks the day recording began, and counts anything already ticked today
     * (so a routine ticked just before updating is not lost). Safe to run again and again.
     */
    private fun startRoutineTracking() {
        val today = Routine.today()
        val s = _state.value
        var changed = false
        val tasks = s.tasks.map { t ->
            if (t.cat == Cat.ROUTINE && t.done && today !in t.doneDays) {
                changed = true
                t.copy(doneDays = Routine.withDay(t.doneDays, today, true))
            } else t
        }
        val since = if (s.routineSince == 0L) today else s.routineSince
        if (changed || since != s.routineSince) change { it.copy(tasks = tasks, routineSince = since) }
    }

    /** Whether the "check out our widgets" popup should be suppressed. */
    fun widgetsPopupDismissed(): Boolean = prefs?.getBoolean("widgets_popup_dismissed", false) ?: false
    fun setWidgetsPopupDismissed(v: Boolean) { prefs?.edit()?.putBoolean("widgets_popup_dismissed", v)?.apply() }

    /** Which app group each App usage widget shows, by widget id. No entry means "the one closest to its limit". */
    fun widgetGroup(widgetId: Int): Long? = prefs?.getLong("widget_group_$widgetId", -1L)?.takeIf { it >= 0 }
    fun setWidgetGroup(widgetId: Int, groupId: Long) { prefs?.edit()?.putLong("widget_group_$widgetId", groupId)?.apply() }
    fun clearWidgetGroup(widgetId: Int) { prefs?.edit()?.remove("widget_group_$widgetId")?.apply() }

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
    fun pokeWidgets() {
        val ctx = appContext ?: return
        try {
            TodoWidgetProvider.updateAll(ctx)
            CalendarWidgetProvider.updateAll(ctx)
            RoutineWidgetProvider.updateAll(ctx)
            StreakSmallWidgetProvider.updateAll(ctx)
            AppGroupSmallWidgetProvider.updateAll(ctx)
        } catch (e: Exception) {
            // widgets are optional; never let this break the app
        }
    }

    /* ---------- Lookups ---------- */

    fun groupById(id: Long): Group? = _state.value.groups.firstOrNull { it.id == id }
    fun taskById(id: Long): Task? = _state.value.tasks.firstOrNull { it.id == id }
    fun isFrozen(): Boolean = _state.value.freezeUntil > System.currentTimeMillis()

    /* ---------- New day: streak, usage and routine tasks reset ---------- */

    fun ensureDay() {
        val today = LocalDate.now()
        val s = _state.value
        if (s.dayKey == today.toString()) return
        val from = runCatching { LocalDate.parse(s.dayKey) }.getOrNull()
        if (from == null || from.isAfter(today)) {
            change { it.copy(dayKey = today.toString()) }
            return
        }
        val r = DayRoll.roll(s, from, today)
        change {
            it.copy(
                streak = r.streak, tasks = r.tasks, groups = r.groups,
                pauses = 0, closed = 0, dayKey = today.toString()
            )
        }
        // A new day: routine tasks were reset and the widgets' week has moved on by a day.
        pokeWidgets()
    }

    /* ---------- Tasks ---------- */

    fun computeRemind(due: Long?, remindMin: Int?, now: Long): Long? {
        if (due == null || remindMin == null) return null
        var r = due - remindMin * MIN_MS
        if (r <= now) r = due
        return if (r > now) r else null
    }

    fun addTask(
        ctx: Context, name: String, cat: Cat, due: Long?, remindMin: Int?,
        startBy: Long? = null, routineAt: Long? = null, repeatMask: Int = Schedule.EVERY_DAY
    ) {
        val now = System.currentTimeMillis()
        var created: Task? = null
        change { s ->
            val hasDue = cat == Cat.IMPORTANT && due != null
            // Start by is for important tasks only, and never after the deadline.
            val start = if (cat == Cat.IMPORTANT) startBy?.let { if (due != null) minOf(it, due) else it } else null
            // A time and repeat are for routines only. Without a time a routine stays a plain daily routine.
            val at = if (cat == Cat.ROUTINE) routineAt else null
            val t = Task(
                id = s.nextId,
                name = name,
                cat = cat,
                due = if (hasDue) due else null,
                remindMin = if (hasDue) remindMin else null,
                remindAt = if (hasDue) computeRemind(due, remindMin, now) else null,
                start = now,
                startBy = start,
                startNotified = start != null && start <= now, // too late to notify about
                routineAt = at,
                repeatMask = if (at != null) repeatMask else Schedule.EVERY_DAY
            )
            created = t
            s.copy(tasks = s.tasks + t, nextId = s.nextId + 1)
        }
        created?.let { Reminders.schedule(ctx, it) }
        pokeWidgets()
    }

    fun toggleTask(ctx: Context, id: Long) {
        ensureDay() // a tick just after midnight must land on the new day
        val today = Routine.today()
        change { s -> s.copy(tasks = s.tasks.map { if (it.id == id) it.withDone(!it.done, today) else it }) }
        taskById(id)?.let { Reminders.schedule(ctx, it); if (it.done) Reminders.dismiss(ctx, id) }
        pokeWidgets()
    }

    fun setDone(ctx: Context, id: Long, done: Boolean) {
        ensureDay()
        val today = Routine.today()
        change { s -> s.copy(tasks = s.tasks.map { if (it.id == id) it.withDone(done, today) else it }) }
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

    /**
     * Puts a removed task back exactly as it was, at its old position in the list (Undo after [removeTask]).
     * Ids only ever count up, so the removed id is still free and the task keeps it.
     */
    fun restoreTask(ctx: Context, task: Task, index: Int) {
        change { s ->
            val at = index.coerceIn(0, s.tasks.size)
            s.copy(tasks = s.tasks.toMutableList().apply { add(at, task) })
        }
        Reminders.schedule(ctx, task)
        pokeWidgets()
    }

    /**
     * Changes when a task matters. Important tasks: deadline, reminder and start by. Routines: time and repeat.
     * Fields that do not belong to the task's category are ignored.
     */
    fun setPlan(ctx: Context, id: Long, due: Long?, remindMin: Int?, startBy: Long?, routineAt: Long?, repeatMask: Int) {
        val now = System.currentTimeMillis()
        change { s ->
            s.copy(tasks = s.tasks.map { t ->
                when {
                    t.id != id -> t
                    t.cat == Cat.IMPORTANT -> {
                        val start = startBy?.let { if (due != null) minOf(it, due) else it }
                        t.copy(
                            due = due,
                            remindMin = if (due != null) remindMin else null,
                            remindAt = computeRemind(due, remindMin, now),
                            reminded = false,
                            startBy = start,
                            // Notify again only if the start time moved to a future moment.
                            startNotified = start != null && (start <= now || (start == t.startBy && t.startNotified))
                        )
                    }
                    t.cat == Cat.ROUTINE -> t.copy(
                        routineAt = routineAt,
                        repeatMask = if (routineAt != null) repeatMask else Schedule.EVERY_DAY
                    )
                    else -> t
                }
            })
        }
        Reminders.dismiss(ctx, id)
        val t = taskById(id)
        if (t != null) Reminders.schedule(ctx, t) else Reminders.cancel(ctx, id)
        pokeWidgets()
    }

    /** The first-run setup was finished or skipped. */
    fun setSetupDone() {
        change { it.copy(setupDone = true) }
    }

    fun setTourDone(done: Boolean) {
        change { it.copy(tourDone = done) }
    }

    fun markStartNotified(id: Long) {
        change { s -> s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(startNotified = true) else it }) }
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

    fun addGroup(
        name: String, apps: List<String>, baseSec: Int, perTaskSec: Int, checkinMin: Int, strict: Boolean,
        reminder: String = "", sleep: Sleep.Mode = Sleep.Mode.OFF
    ): Long {
        var id = 0L
        change { s ->
            id = s.nextId
            s.copy(
                groups = s.groups + Group(
                    id = s.nextId, name = name, apps = apps, limitMin = null,
                    baseSec = baseSec, perTaskSec = perTaskSec, checkinMin = checkinMin, strict = strict,
                    reminder = cleanReminder(reminder), sleep = sleep
                ),
                nextId = s.nextId + 1
            )
        }
        pokeWidgets()
        return id
    }

    fun updateGroup(
        id: Long, name: String, apps: List<String>, baseSec: Int, perTaskSec: Int, checkinMin: Int, strict: Boolean,
        reminder: String = "", sleep: Sleep.Mode = Sleep.Mode.OFF
    ) {
        change { s ->
            s.copy(groups = s.groups.map {
                if (it.id == id) it.copy(
                    name = name, apps = apps,
                    baseSec = baseSec, perTaskSec = perTaskSec, checkinMin = checkinMin, strict = strict,
                    reminder = cleanReminder(reminder), sleep = sleep
                ) else it
            })
        }
        pokeWidgets()
    }

    fun deleteGroup(id: Long) {
        change { s -> s.copy(groups = s.groups.filter { it.id != id }) }
        pokeWidgets()
    }

    /** Changes a group's daily limit. Raising it or turning it off breaks the streak (see [StreakRules]). */
    fun setLimit(id: Long, limitMin: Int?) {
        val before = _state.value.groups.firstOrNull { it.id == id } ?: return
        change { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(limitMin = limitMin) else it }) }
        if (StreakRules.limitChangeBreaks(before.limitMin, limitMin)) breakStreak(StreakRules.limitReason(before.name, limitMin))
        pokeWidgets()
    }

    /** Called once a second while you use a guarded app. Saved to disk by [flush]. */
    fun addUsage(id: Long, sec: Long) {
        change(persist = false) { s ->
            s.copy(groups = s.groups.map { if (it.id == id) it.copy(usedSec = it.usedSec + sec) else it })
        }
    }

    fun setUsed(id: Long, sec: Long) {
        change { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(usedSec = sec) else it }) }
        pokeWidgets()
    }

    fun markOver(id: Long) {
        change { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(overOpens = it.overOpens + 1) else it }) }
        pokeWidgets()
    }

    /* ---------- Streak, freeze, counters ---------- */

    fun breakStreak(reason: String) {
        change { s ->
            if (s.streak.brokenToday) s
            else s.copy(streak = s.streak.copy(current = 0, brokenToday = true, reason = reason))
        }
        pokeWidgets()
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
        change(persist = false) { it.copy(supporter = v) }
        // commit() (not apply()) so the write is on disk before Billing consumes the tip.
        prefs?.edit()?.putString(KEY, stateToJson(_state.value).toString())?.commit()
    }

    fun setSettings(f: (Settings) -> Settings) {
        val before = _state.value.settings
        change { it.copy(settings = f(it.settings)) }
        val after = _state.value.settings
        if (before.mode != after.mode || before.palette != after.palette) pokeWidgets()
    }

    fun clearAll(ctx: Context) {
        _state.value.tasks.forEach { Reminders.cancel(ctx, it.id); Reminders.dismiss(ctx, it.id) }
        _state.value = AppState(dayKey = LocalDate.now().toString())
        // Clearing means clearing: the recovery copies must not bring the old data back.
        prefs?.edit()?.remove(KEY_BACKUP)?.remove(KEY_DAMAGED)?.apply()
        flush()
        pokeWidgets()
    }
}
