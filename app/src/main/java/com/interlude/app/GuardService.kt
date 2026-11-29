package com.interlude.app

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager

const val MODE_OPEN = "open"
const val MODE_CHECKIN = "checkin"
const val MODE_BLOCKED = "blocked"
const val MODE_TIMESUP = "timesup"
const val MODE_SLEEP = "sleep"

/**
 * The heart of the app. Android tells this service whenever a new window comes to the front.
 * If it belongs to a guarded app, we show the floating window. While you use the app we count the time.
 *
 * Time check rule: after you pass the wait, quick returns to the same group skip the pause and keep counting
 * toward your next time check. Being away for the time-check length (or more) starts fresh with the full wait.
 */
class GuardService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: GuardService? = null

        private const val TAG = "Interlude"

        const val EXTRA_MODE = "mode"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_GROUP = "group"
        const val EXTRA_MULT = "mult"
        const val EXTRA_SINCE = "since"

        /** Where the running session is kept, so a killed service can pick it up again. */
        private const val SESSION_PREFS = "interlude_session"

        /** A saved session older than this is not trusted: the user has probably left the app. */
        private const val RESUME_WINDOW_MS = 60_000L
    }

    private class Session(
        val pkg: String,
        val groupId: Long,
        val free: Boolean,
        val mult: Int,
        val enforce: Boolean
    ) {
        var sinceCheck = 0
        var paused = false

        /** The user got past the sleep screen in this session, so it must not come back until they open an app again. */
        var sleepOk = false
    }

    /** Per-group memory that lets a quick return skip the pause. Cleared every new day. */
    private class Clock {
        var useSec = 0
        var leftAt = 0L
        var unlocked = false
    }

    private val handler = Handler(Looper.getMainLooper())
    private var lastPkg: String? = null
    private var floatVisible = false
    private var session: Session? = null
    private var ticks = 0
    private val clocks = HashMap<Long, Clock>()
    private var clockDay = ""

    /** If Android refuses to start the floating window, don't stay stuck waiting for it. */
    private val launchTimeout = Runnable { floatVisible = false }

    /** The phone's own dialer, found once. Sleep mode never covers it. */
    private val dialer: String? by lazy { defaultDialerPackage(this) }

    /** Is Sleep mode in force for this app right now, in the given mode? */
    private fun sleepApplies(g: Group, pkg: String, mode: Sleep.Mode): Boolean {
        if (g.sleep != mode) return false
        if (Sleep.exempt(pkg, dialer, packageName)) return false
        return Sleep.isActive(Store.state.value.settings.sleepPlan(), System.currentTimeMillis())
    }

    private val ticker = object : Runnable {
        override fun run() {
            try {
                tick()
            } catch (e: Exception) {
                Log.e(TAG, "tick failed", e)
            }
            if (session != null) handler.postDelayed(this, 1000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        try {
            Store.init(applicationContext)
            Guardian.ensureChannels(this)
            Guardian.clearAlert(this)
            applyKeepAlive()
            Guardian.scheduleWatchdog(this)
            resumeSavedSession()
        } catch (e: Exception) {
            Log.e(TAG, "setup failed", e)
        }
    }

    /** Keeps the running session on disk (or clears it when there is none, or it is waiting on the floating window). */
    private fun saveSession() {
        val s = session
        val e = getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE).edit()
        if (s == null || s.paused) {
            e.clear()
        } else {
            e.putString("pkg", s.pkg).putLong("group", s.groupId).putBoolean("free", s.free)
                .putInt("mult", s.mult).putBoolean("enforce", s.enforce).putInt("since", s.sinceCheck)
                .putLong("at", System.currentTimeMillis())
        }
        e.apply()
    }

    /**
     * After Android restarts the service while a guarded app was open, carry on counting that session.
     * No screen content is read: the app is only trusted for a short time, and the next window change ends it as usual.
     */
    private fun resumeSavedSession() {
        val p = getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        val pkg = p.getString("pkg", null) ?: return
        val at = p.getLong("at", 0L)
        val groupId = p.getLong("group", 0L)
        val free = p.getBoolean("free", false)
        val mult = p.getInt("mult", 1)
        val enforce = p.getBoolean("enforce", false)
        val since = p.getInt("since", 0)
        p.edit().clear().apply()
        if (session != null || !Store.state.value.consent) return
        if (System.currentTimeMillis() - at > RESUME_WINDOW_MS) return
        if (Store.groupById(groupId) == null) return
        val s = Session(pkg, groupId, free, mult, enforce)
        s.sinceCheck = since
        lastPkg = pkg
        session = s
        ticks = 0
        handler.postDelayed(ticker, 1000)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        try {
            // Don't lose the last few seconds of use, and remember the session for the restart.
            Store.flush()
            saveSession()
        } catch (e: Exception) {
            Log.e(TAG, "stop save failed", e)
        }
        if (instance === this) instance = null
        try {
            Guardian.check(applicationContext)
        } catch (e: Exception) {
            Log.e(TAG, "stop check failed", e)
        }
        super.onDestroy()
    }

    /**
     * Shows or hides the quiet "guarding" notification. Where the phone allows it we also run as a
     * foreground service, which makes some phones less likely to stop us in the background.
     */
    fun applyKeepAlive() {
        val on = Store.state.value.settings.keepAlive && Guardian.shouldBeOn()
        try {
            if (on) {
                val n = Guardian.statusNotification(this)
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(Guardian.ID_STATUS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                } else {
                    startForeground(Guardian.ID_STATUS, n)
                }
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
                Guardian.cancelStatus(this)
            }
        } catch (e: Exception) {
            // Some phones refuse a foreground service here. Fall back to a plain notification.
            Log.w(TAG, "foreground service refused", e)
            try {
                val nm = getSystemService(android.app.NotificationManager::class.java)
                if (on) nm.notify(Guardian.ID_STATUS, Guardian.statusNotification(this)) else nm.cancel(Guardian.ID_STATUS)
            } catch (e2: Exception) {
                Log.w(TAG, "status notification failed", e2)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            handleEvent(event)
        } catch (e: Exception) {
            Log.e(TAG, "event failed", e)
        }
    }

    private fun handleEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // Nothing is looked at until the user has read and agreed to the disclosure.
        if (!Store.state.value.consent) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) {
            // Our floating window and its dialogs are not "leaving the app". Opening Interlude's own screen is.
            val cls = event.className?.toString()
            if (floatVisible || cls != MainActivity::class.java.name || pkg == lastPkg) return
            onForeground(pkg)
            return
        }
        if (pkg == lastPkg) return
        if (isIgnored(pkg)) return
        onForeground(pkg)
    }

    /** System bars, dialogs from Android itself and keyboards are not "apps you opened". */
    private fun isIgnored(pkg: String): Boolean {
        if (pkg == "com.android.systemui" || pkg == "android") return true
        return try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.any { it.packageName == pkg }
        } catch (e: Exception) {
            false
        }
    }

    private fun onForeground(pkg: String) {
        lastPkg = pkg
        Store.init(applicationContext)
        Store.ensureDay()
        val dayKey = Store.state.value.dayKey
        if (dayKey != clockDay) {
            clocks.clear()
            clockDay = dayKey
        }

        val current = session
        if (current != null && current.pkg != pkg) endSession()

        val st = Store.state.value
        val g = st.groups.firstOrNull { pkg in it.apps } ?: return
        if (floatVisible || session != null) return

        if (Store.isFrozen()) {
            startSession(pkg, g.id, free = true, mult = 1)
            return
        }

        // Sleep mode, Block: every time one of the group's apps opens, the sleep screen comes up. Freeze (above) skips it.
        if (sleepApplies(g, pkg, Sleep.Mode.BLOCK)) {
            Store.countPause()
            launchFloating(MODE_SLEEP, pkg, g.id, 1)
            return
        }

        // Quick return: you already passed the wait and were away for less than the time-check length.
        val n = g.checkinMin
        val clk = clocks[g.id]
        if (clk != null && isQuickReturn(clk.unlocked, n, g.isOver, SystemClock.elapsedRealtime() - clk.leftAt)) {
            startSession(pkg, g.id, free = false, mult = 1, resumeSec = clk.useSec)
            return
        }
        if (clk != null) {
            clk.unlocked = false
            clk.useSec = 0
        }

        Store.countPause()
        val over = g.isOver
        val exp = minOf(g.overOpens + 1, 10)
        val mult = if (over) (1 shl exp) else 1
        val mode = if (over && g.strict) MODE_BLOCKED else MODE_OPEN
        launchFloating(mode, pkg, g.id, mult)
    }

    /* ---------- Called by the floating window ---------- */

    fun onContinue(pkg: String, groupId: Long, over: Boolean, mult: Int) {
        floatVisible = false
        val g = Store.groupById(groupId) ?: return
        if (over) {
            Store.markOver(groupId)
            Store.breakStreak("You went over the daily time limit for " + g.name)
        }
        startSession(pkg, groupId, free = false, mult = if (over) mult else 1)
        val clk = clocks.getOrPut(groupId) { Clock() }
        clk.unlocked = true
        clk.useSec = 0
    }

    fun onCheckinContinue() {
        floatVisible = false
        val s = session ?: return
        s.paused = false
        s.sinceCheck = 0
        val clk = clocks.getOrPut(s.groupId) { Clock() }
        clk.unlocked = true
        clk.useSec = 0
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, 1000)
    }

    /**
     * "Open anyway" on the sleep screen, after the long wait. It breaks the streak. If bedtime arrived while the app was
     * already open the session is only paused, so it carries on. Otherwise a new session starts.
     */
    fun onSleepContinue(pkg: String, groupId: Long) {
        floatVisible = false
        Store.breakStreak("You used an app during sleep time")
        val s = session
        if (s != null && s.groupId == groupId && s.paused) {
            s.paused = false
            s.sleepOk = true
            handler.removeCallbacks(ticker)
            handler.postDelayed(ticker, 1000)
        } else {
            startSession(pkg, groupId, free = false, mult = 1)
            session?.sleepOk = true
        }
    }

    /** Close button on the open window, the blocked window, a time check or the sleep screen. */
    fun onFloatClose(mode: String) {
        floatVisible = false
        if (mode == MODE_CHECKIN || mode == MODE_SLEEP) endSession()
        if (mode == MODE_OPEN || mode == MODE_BLOCKED || mode == MODE_SLEEP) Store.countClosed()
        goHome()
    }

    fun onTimesUpOk() {
        floatVisible = false
        goHome()
    }

    /** Freeze chosen from the floating window: the app opens with no pause. */
    fun onFrozen(pkg: String, groupId: Long) {
        floatVisible = false
        endSession()
        startSession(pkg, groupId, free = true, mult = 1)
    }

    /** The floating window did appear, so cancel the launch safety net. */
    fun onFloatingShown() {
        handler.removeCallbacks(launchTimeout)
    }

    /** The window closed for any reason (Home, Recents, finished). */
    fun onFloatingGone() {
        handler.removeCallbacks(launchTimeout)
        floatVisible = false
        val s = session
        if (s != null && s.paused) endSession()
    }

    fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    /* ---------- Sessions: time spent inside an allowed app ---------- */

    private fun startSession(pkg: String, groupId: Long, free: Boolean, mult: Int, resumeSec: Int = 0) {
        val g = Store.groupById(groupId) ?: return
        handler.removeCallbacks(ticker)
        val enforce = !free && g.limitMin != null && !g.isOver
        val s = Session(pkg, groupId, free, mult, enforce)
        s.sinceCheck = resumeSec
        session = s
        ticks = 0
        saveSession()
        handler.postDelayed(ticker, 1000)
    }

    private fun endSession() {
        handler.removeCallbacks(ticker)
        val s = session
        if (s != null && !s.free) {
            val clk = clocks.getOrPut(s.groupId) { Clock() }
            clk.useSec = s.sinceCheck
            clk.leftAt = SystemClock.elapsedRealtime()
            // A time check was due and never passed, so the next open starts with the full wait.
            if (s.paused) clk.unlocked = false
        }
        session = null
        saveSession()
        Store.flush()
    }

    private fun isInteractive(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return pm.isInteractive && !km.isKeyguardLocked
    }

    private fun tick() {
        val s = session ?: return
        if (s.paused) return
        if (lastPkg != s.pkg) {
            endSession()
            return
        }
        Store.ensureDay()
        val g = Store.groupById(s.groupId)
        if (g == null) {
            endSession()
            return
        }
        if (!isInteractive()) return

        // Bedtime arrived while you were in a Block group's app: the sleep screen comes up right away.
        if (!s.free && !s.sleepOk && sleepApplies(g, s.pkg, Sleep.Mode.BLOCK)) {
            s.paused = true
            Store.countPause()
            Store.flush()
            launchFloating(MODE_SLEEP, s.pkg, g.id, 1)
            return
        }

        // Sleep mode, Count double: time in the group runs out twice as fast.
        Store.addUsage(g.id, if (sleepApplies(g, s.pkg, Sleep.Mode.DOUBLE)) 2L else 1L)
        s.sinceCheck += 1
        ticks += 1
        if (ticks % 10 == 0) { Store.flush(); saveSession() }

        val now = Store.groupById(s.groupId) ?: return
        val limit = now.limitSec
        if (s.enforce && limit != null && now.usedSec >= limit) {
            Store.setUsed(now.id, limit)
            val pkg = s.pkg
            endSession()
            goHome()
            launchFloating(MODE_TIMESUP, pkg, now.id, 1)
            return
        }

        val checkin = now.checkinMin
        if (!s.free && checkin > 0 && s.sinceCheck >= checkin * 60) {
            s.paused = true
            Store.flush()
            launchFloating(MODE_CHECKIN, s.pkg, s.groupId, s.mult, s.sinceCheck)
        }
    }

    private fun launchFloating(mode: String, pkg: String, groupId: Long, mult: Int, sinceCheck: Int = 0) {
        floatVisible = true
        val i = Intent(this, FloatingActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(EXTRA_MODE, mode)
            putExtra(EXTRA_PKG, pkg)
            putExtra(EXTRA_GROUP, groupId)
            putExtra(EXTRA_MULT, mult)
            putExtra(EXTRA_SINCE, sinceCheck)
        }
        handler.removeCallbacks(launchTimeout)
        handler.postDelayed(launchTimeout, 3000)
        try {
            startActivity(i)
        } catch (e: Exception) {
            handler.removeCallbacks(launchTimeout)
            floatVisible = false
        }
    }
}
