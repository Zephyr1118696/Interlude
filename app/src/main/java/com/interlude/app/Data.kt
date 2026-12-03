package com.interlude.app

import org.json.JSONArray
import org.json.JSONObject

enum class Cat(val label: String, val order: Int) {
    IMPORTANT("Important", 0),
    ROUTINE("Routine", 1),
    OPTIONAL("Optional", 2)
}

data class Task(
    val id: Long,
    val name: String,
    val cat: Cat,
    val done: Boolean = false,
    /** The epoch day this task was marked done. Null for routines and for tasks done before save schema 2. */
    val doneDay: Long? = null,
    val due: Long? = null,
    /** Minutes before the deadline to remind, or null for no reminder. */
    val remindMin: Int? = 60,
    val remindAt: Long? = null,
    val reminded: Boolean = false,
    /** When the task was added. Start of its bar in the Gantt widget. Null for tasks saved before start dates were recorded. */
    val start: Long? = null,
    /** Routine tasks only: the days (as epoch days) this task was ticked. See [Routine]. */
    val doneDays: List<Long> = emptyList(),
    /** Important tasks only: adds waiting time only from this moment (epoch ms). Null = counts from the start. See [Schedule]. */
    val startBy: Long? = null,
    /** True once the "time to start" notification was shown, or its time had already passed when it was set. */
    val startNotified: Boolean = false,
    /** Routine tasks only: first date and time of day (epoch ms). Null = no time set, counts all day as before save schema 2. */
    val routineAt: Long? = null,
    /** Routine tasks only: weekdays it repeats on (Monday = bit 0, Sunday = bit 6). 127 = every day, 0 = once. */
    val repeatMask: Int = Schedule.EVERY_DAY
)

/**
 * How soon a task is wanted, for ranking inside its category: an Important or Optional task by its deadline,
 * a routine by its time of day (a one-off routine too, so "9 AM" ranks before "6 PM"). Nothing set ranks last.
 */
private fun whenWanted(t: Task): Long =
    if (t.cat == Cat.ROUTINE) Schedule.atTime(t)?.toSecondOfDay()?.toLong() ?: Long.MAX_VALUE
    else t.due ?: Long.MAX_VALUE

/**
 * The one order every task list uses, so a task is never ranked differently in two places:
 * unfinished before done, then Important, Routine, Optional, then the soonest deadline or routine time
 * (none last), then oldest first.
 */
val taskPriorityOrder: Comparator<Task> =
    compareBy<Task>({ it.done }, { it.cat.order }, { whenWanted(it) }, { it.id })

/** True when a task in [now] is done that [before] (id to done) had as not done: the user just ticked something. */
fun tickedSince(before: Map<Long, Boolean>, now: List<Task>): Boolean =
    now.any { it.done && before[it.id] == false }

/** A set of apps (package names) that share one daily time limit. */
data class Group(
    val id: Long,
    val name: String,
    val apps: List<String>,
    val limitMin: Int?,
    // The four rules below belong to the group. They are required on purpose: there is no global default to
    // fall back on, so every place that makes a group must say what its rules are.
    /** Seconds added to every wait for this group. */
    val baseSec: Int,
    /** Seconds added to the wait for each unfinished routine or important task. */
    val perTaskSec: Int,
    /** Minutes of use before the pause window comes back. 0 means never. */
    val checkinMin: Int,
    /** When the group runs out of time, block its apps until tomorrow. */
    val strict: Boolean,
    /**
     * A line the user writes for this group. It shows for about two seconds before the wait, every time one of the
     * group's apps opens and at every time check. Empty means no reminder. Optional, unlike the four rules above.
     */
    val reminder: String = "",
    /** What this group does during sleep hours. Off by default, like the reminder it is optional. */
    val sleep: Sleep.Mode = Sleep.Mode.OFF,
    val usedSec: Long = 0L,
    val overOpens: Int = 0
) {
    val limitSec: Long? get() = limitMin?.let { it * 60L }
    val remainingSec: Long? get() = limitSec?.let { maxOf(0L, it - usedSec) }
    val isOver: Boolean get() = limitSec?.let { usedSec >= it } ?: false
}

data class Settings(
    // LEGACY (before save schema 2): these four used to be global. Each group now has its own copy (see [Group]).
    // They are kept only so old saves load: on load, a group saved without its own rules gets a copy of these.
    // Nothing else reads them, and no screen edits them any more.
    val baseSec: Int = 5,
    val perTaskSec: Int = 5,
    val strict: Boolean = false,
    val checkinMin: Int = 10,
    val palette: String = "graphite",
    val mode: String = "system",
    /** Id of a font in [FontChoices]. */
    val font: String = "inter",
    /** Show the quiet "guarding" notification (and run as a foreground service where allowed). */
    val keepAlive: Boolean = true,
    /** Sleep hours (see [Sleep]): bedtime and wake time as minutes after midnight, and the nights they apply to. */
    val bedMin: Int = Sleep.DEFAULT_BED,
    val wakeMin: Int = Sleep.DEFAULT_WAKE,
    val sleepNights: Int = Schedule.EVERY_DAY,
    /** How long the sleep screen makes you wait before an app opens. */
    val sleepWaitSec: Int = Sleep.DEFAULT_WAIT_SEC,
    /** Reminder screen animation style: "circle", "rectangle" or "pulse". */
    val reminderAnim: String = "circle",
    /** How the task checkbox animates when ticked: "pop", "draw" or "subtle" (see [TickStyles]). */
    val tickAnim: String = TICK_POP
)

data class DayRec(val label: String, val ok: Boolean)

data class Streak(
    val current: Int = 0,
    val best: Int = 0,
    val brokenToday: Boolean = false,
    val reason: String = "",
    val history: List<DayRec> = emptyList()
)

data class AppState(
    val tasks: List<Task> = emptyList(),
    val groups: List<Group> = emptyList(),
    val settings: Settings = Settings(),
    val streak: Streak = Streak(),
    val freezeUntil: Long = 0L,
    val pauses: Int = 0,
    val closed: Int = 0,
    val dayKey: String = "",
    val nextId: Long = 1L,
    /** True once the user has read and agreed to the Accessibility disclosure. */
    val consent: Boolean = false,
    /** Honor-system flag: unlocks the Supporter badge and extra themes. */
    val supporter: Boolean = false,
    /** First day (epoch day) routine ticks were recorded. Days before it show as blank, never "missed". 0 = not set yet. */
    val routineSince: Long = 0L,
    /** Longest run of days with every routine task done. */
    /** Legacy: the old routine-task streak. Kept so old saves still load; nothing reads it any more. */
    val routineBest: Int = 0,
    /** The first-run setup has been finished or skipped. Saves from before save schema 2 that already hold data count as done. */
    val setupDone: Boolean = false,
    /** The first-run tour has been finished or skipped. */
    val tourDone: Boolean = false
)

/* ---------- Small helpers used by the service and the floating window ---------- */

/** The sleep hours as a [Sleep.Plan]. */
fun Settings.sleepPlan(): Sleep.Plan = Sleep.Plan(bedMin, wakeMin, sleepNights)

/** The longest reminder a group can have. */
const val MAX_REMINDER = 80

/** Sentinel stored in [Group.reminder] when the default reminder is chosen. */
const val DEFAULT_REMINDER = "[[default]]"

/** What gets saved: no stray spaces at the ends, and never longer than [MAX_REMINDER]. */
fun cleanReminder(s: String): String = s.trim().take(MAX_REMINDER).trim()

/** The reminder to show for a group, or null when it has none. */
fun Group.reminderOrNull(): String? = cleanReminder(reminder).ifEmpty { null }

fun AppState.countedTasks(nowMs: Long = System.currentTimeMillis()): List<Task> = tasks.filter { Schedule.counts(it, nowMs) }

fun AppState.rawWaitSec(g: Group, nowMs: Long = System.currentTimeMillis()): Int =
    g.baseSec + g.perTaskSec * countedTasks(nowMs).size

/* ---------- JSON (plain org.json, no extra libraries) ---------- */

private fun JSONObject.longOrNull(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null
private fun JSONObject.intOrNull(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null

fun taskToJson(t: Task): JSONObject = JSONObject().apply {
    put("id", t.id)
    put("name", t.name)
    put("cat", t.cat.name)
    put("done", t.done)
    t.doneDay?.let { put("doneDay", it) }
    t.due?.let { put("due", it) }
    t.remindMin?.let { put("remindMin", it) }
    t.remindAt?.let { put("remindAt", it) }
    put("reminded", t.reminded)
    t.start?.let { put("start", it) }
    if (t.doneDays.isNotEmpty()) put("doneDays", JSONArray().apply { t.doneDays.forEach { put(it) } })
    t.startBy?.let { put("startBy", it) }
    if (t.startNotified) put("startNotified", true)
    t.routineAt?.let { put("routineAt", it) }
    if (t.repeatMask != Schedule.EVERY_DAY) put("repeatMask", t.repeatMask)
}

fun taskFromJson(o: JSONObject): Task = Task(
    id = o.getLong("id"),
    name = o.getString("name"),
    cat = runCatching { Cat.valueOf(o.getString("cat")) }.getOrDefault(Cat.OPTIONAL),
    done = o.optBoolean("done", false),
    doneDay = o.longOrNull("doneDay"),
    due = o.longOrNull("due"),
    remindMin = o.intOrNull("remindMin"),
    remindAt = o.longOrNull("remindAt"),
    reminded = o.optBoolean("reminded", false),
    start = o.longOrNull("start"),
    doneDays = o.optJSONArray("doneDays")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
    startBy = o.longOrNull("startBy"),
    startNotified = o.optBoolean("startNotified", false),
    routineAt = o.longOrNull("routineAt"),
    repeatMask = o.optInt("repeatMask", Schedule.EVERY_DAY)
)

fun groupToJson(g: Group): JSONObject = JSONObject().apply {
    put("id", g.id)
    put("name", g.name)
    put("apps", JSONArray().apply { g.apps.forEach { put(it) } })
    g.limitMin?.let { put("limitMin", it) }
    put("baseSec", g.baseSec)
    put("perTaskSec", g.perTaskSec)
    put("checkinMin", g.checkinMin)
    put("strict", g.strict)
    if (g.reminder.isNotEmpty()) put("reminder", g.reminder)
    if (g.sleep != Sleep.Mode.OFF) put("sleep", g.sleep.name)
    put("usedSec", g.usedSec)
    put("overOpens", g.overOpens)
}

/**
 * [legacy] is the old global settings. A group saved before save schema 2 has no rules of its own, so it gets a copy of
 * them and keeps behaving exactly as before. Groups saved since schema 2 use their own values.
 */
fun groupFromJson(o: JSONObject, legacy: Settings): Group {
    val arr = o.optJSONArray("apps") ?: JSONArray()
    val apps = (0 until arr.length()).map { arr.getString(it) }
    return Group(
        id = o.getLong("id"),
        name = o.getString("name"),
        apps = apps,
        limitMin = o.intOrNull("limitMin"),
        baseSec = o.optInt("baseSec", legacy.baseSec),
        perTaskSec = o.optInt("perTaskSec", legacy.perTaskSec),
        checkinMin = o.optInt("checkinMin", legacy.checkinMin),
        strict = o.optBoolean("strict", legacy.strict),
        reminder = o.optString("reminder", ""),
        sleep = Sleep.Mode.values().firstOrNull { it.name == o.optString("sleep", "") } ?: Sleep.Mode.OFF,
        usedSec = o.optLong("usedSec", 0L),
        overOpens = o.optInt("overOpens", 0)
    )
}

fun stateToJson(s: AppState): JSONObject = JSONObject().apply {
    put("tasks", JSONArray().apply { s.tasks.forEach { put(taskToJson(it)) } })
    put("groups", JSONArray().apply { s.groups.forEach { put(groupToJson(it)) } })
    put("settings", JSONObject().apply {
        put("baseSec", s.settings.baseSec)
        put("perTaskSec", s.settings.perTaskSec)
        put("strict", s.settings.strict)
        put("checkinMin", s.settings.checkinMin)
        put("palette", s.settings.palette)
        put("mode", s.settings.mode)
        put("font", s.settings.font)
        put("bedMin", s.settings.bedMin)
        put("wakeMin", s.settings.wakeMin)
        put("sleepNights", s.settings.sleepNights)
        put("sleepWaitSec", s.settings.sleepWaitSec)
        put("keepAlive", s.settings.keepAlive)
        put("reminderAnim", s.settings.reminderAnim)
        put("tickAnim", s.settings.tickAnim)
    })
    put("streak", JSONObject().apply {
        put("current", s.streak.current)
        put("best", s.streak.best)
        put("brokenToday", s.streak.brokenToday)
        put("reason", s.streak.reason)
        put("history", JSONArray().apply {
            s.streak.history.forEach { put(JSONObject().apply { put("label", it.label); put("ok", it.ok) }) }
        })
    })
    put("freezeUntil", s.freezeUntil)
    put("pauses", s.pauses)
    put("closed", s.closed)
    put("dayKey", s.dayKey)
    put("nextId", s.nextId)
    put("consent", s.consent)
    put("supporter", s.supporter)
    put("routineSince", s.routineSince)
    put("routineBest", s.routineBest)
    put("setupDone", s.setupDone)
    put("tourDone", s.tourDone)
}

/** [onDropped] is told how many single tasks or groups could not be read and were left out. */
fun stateFromJson(o: JSONObject, onDropped: (Int) -> Unit = {}): AppState {
    val ta = o.optJSONArray("tasks") ?: JSONArray()
    val ga = o.optJSONArray("groups") ?: JSONArray()
    val so = o.optJSONObject("settings") ?: JSONObject()
    val sk = o.optJSONObject("streak") ?: JSONObject()
    val ha = sk.optJSONArray("history") ?: JSONArray()
    val d = Settings()
    val hasData = o.optBoolean("consent", false) || ga.length() > 0 || ta.length() > 0
    // Read the settings first: groups from before save schema 2 copy their rules from them.
    val settings = Settings(
        baseSec = so.optInt("baseSec", d.baseSec),
        perTaskSec = so.optInt("perTaskSec", d.perTaskSec),
        strict = so.optBoolean("strict", d.strict),
        checkinMin = so.optInt("checkinMin", d.checkinMin),
        palette = so.optString("palette", d.palette),
        mode = so.optString("mode", d.mode),
        font = so.optString("font", d.font),
        keepAlive = so.optBoolean("keepAlive", d.keepAlive),
        bedMin = so.optInt("bedMin", d.bedMin),
        wakeMin = so.optInt("wakeMin", d.wakeMin),
        sleepNights = so.optInt("sleepNights", d.sleepNights),
        sleepWaitSec = so.optInt("sleepWaitSec", d.sleepWaitSec),
        reminderAnim = so.optString("reminderAnim", d.reminderAnim),
        tickAnim = so.optString("tickAnim", d.tickAnim)
    )
    var dropped = 0
    val tasks = (0 until ta.length()).mapNotNull {
        runCatching { taskFromJson(ta.getJSONObject(it)) }.getOrNull().also { t -> if (t == null) dropped++ }
    }
    val groups = (0 until ga.length()).mapNotNull {
        runCatching { groupFromJson(ga.getJSONObject(it), settings) }.getOrNull().also { g -> if (g == null) dropped++ }
    }
    if (dropped > 0) onDropped(dropped)
    return AppState(
        tasks = tasks,
        groups = groups,
        settings = settings,
        streak = Streak(
            current = sk.optInt("current", 0),
            best = sk.optInt("best", 0),
            brokenToday = sk.optBoolean("brokenToday", false),
            reason = sk.optString("reason", ""),
            history = (0 until ha.length()).map {
                val h = ha.getJSONObject(it)
                DayRec(h.optString("label", ""), h.optBoolean("ok", true))
            }
        ),
        freezeUntil = o.optLong("freezeUntil", 0L),
        pauses = o.optInt("pauses", 0),
        closed = o.optInt("closed", 0),
        dayKey = o.optString("dayKey", ""),
        nextId = o.optLong("nextId", 1L),
        consent = o.optBoolean("consent", false),
        supporter = o.optBoolean("supporter", false),
        routineSince = o.optLong("routineSince", 0L),
        routineBest = o.optInt("routineBest", 0),
        // A save from before save schema 2 that already holds anything (agreed, groups or tasks) is not a new user: no first-run setup or tour.
        setupDone = o.optBoolean("setupDone", hasData),
        tourDone = o.optBoolean("tourDone", hasData)
    )
}
