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
    val due: Long? = null,
    /** Minutes before the deadline to remind, or null for no reminder. */
    val remindMin: Int? = 60,
    val remindAt: Long? = null,
    val reminded: Boolean = false,
    /** When the task was added. Start of its bar in the Gantt widget. Null for tasks saved before 1.5. */
    val start: Long? = null
)

/** A set of apps (package names) that share one daily time limit. */
data class Group(
    val id: Long,
    val name: String,
    val apps: List<String>,
    val limitMin: Int?,
    val usedSec: Long = 0L,
    val overOpens: Int = 0
) {
    val limitSec: Long? get() = limitMin?.let { it * 60L }
    val remainingSec: Long? get() = limitSec?.let { maxOf(0L, it - usedSec) }
    val isOver: Boolean get() = limitSec?.let { usedSec >= it } ?: false
}

data class Settings(
    val baseSec: Int = 5,
    val perTaskSec: Int = 5,
    val strict: Boolean = false,
    val checkinMin: Int = 10,
    val palette: String = "graphite",
    val mode: String = "system",
    /** Id of a font in [FontChoices]. */
    val font: String = "inter",
    /** Show the quiet "guarding" notification (and run as a foreground service where allowed). */
    val keepAlive: Boolean = true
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
    val supporter: Boolean = false
)

/* ---------- Small helpers used by the service and the floating window ---------- */

/** Tasks that add time to the wait: unfinished routine and important ones. */
fun AppState.countedTasks(): List<Task> = tasks.filter { !it.done && it.cat != Cat.OPTIONAL }

fun AppState.rawWaitSec(): Int = settings.baseSec + settings.perTaskSec * countedTasks().size

/* ---------- JSON (plain org.json, no extra libraries) ---------- */

private fun JSONObject.longOrNull(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null
private fun JSONObject.intOrNull(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null

fun taskToJson(t: Task): JSONObject = JSONObject().apply {
    put("id", t.id)
    put("name", t.name)
    put("cat", t.cat.name)
    put("done", t.done)
    t.due?.let { put("due", it) }
    t.remindMin?.let { put("remindMin", it) }
    t.remindAt?.let { put("remindAt", it) }
    put("reminded", t.reminded)
    t.start?.let { put("start", it) }
}

fun taskFromJson(o: JSONObject): Task = Task(
    id = o.getLong("id"),
    name = o.getString("name"),
    cat = runCatching { Cat.valueOf(o.getString("cat")) }.getOrDefault(Cat.OPTIONAL),
    done = o.optBoolean("done", false),
    due = o.longOrNull("due"),
    remindMin = o.intOrNull("remindMin"),
    remindAt = o.longOrNull("remindAt"),
    reminded = o.optBoolean("reminded", false),
    start = o.longOrNull("start")
)

fun groupToJson(g: Group): JSONObject = JSONObject().apply {
    put("id", g.id)
    put("name", g.name)
    put("apps", JSONArray().apply { g.apps.forEach { put(it) } })
    g.limitMin?.let { put("limitMin", it) }
    put("usedSec", g.usedSec)
    put("overOpens", g.overOpens)
}

fun groupFromJson(o: JSONObject): Group {
    val arr = o.optJSONArray("apps") ?: JSONArray()
    val apps = (0 until arr.length()).map { arr.getString(it) }
    return Group(
        id = o.getLong("id"),
        name = o.getString("name"),
        apps = apps,
        limitMin = o.intOrNull("limitMin"),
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
        put("keepAlive", s.settings.keepAlive)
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
}

fun stateFromJson(o: JSONObject): AppState {
    val ta = o.optJSONArray("tasks") ?: JSONArray()
    val ga = o.optJSONArray("groups") ?: JSONArray()
    val so = o.optJSONObject("settings") ?: JSONObject()
    val sk = o.optJSONObject("streak") ?: JSONObject()
    val ha = sk.optJSONArray("history") ?: JSONArray()
    val d = Settings()
    return AppState(
        tasks = (0 until ta.length()).map { taskFromJson(ta.getJSONObject(it)) },
        groups = (0 until ga.length()).map { groupFromJson(ga.getJSONObject(it)) },
        settings = Settings(
            baseSec = so.optInt("baseSec", d.baseSec),
            perTaskSec = so.optInt("perTaskSec", d.perTaskSec),
            strict = so.optBoolean("strict", d.strict),
            checkinMin = so.optInt("checkinMin", d.checkinMin),
            palette = so.optString("palette", d.palette),
            mode = so.optString("mode", d.mode),
            font = so.optString("font", d.font),
            keepAlive = so.optBoolean("keepAlive", d.keepAlive)
        ),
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
        supporter = o.optBoolean("supporter", false)
    )
}
