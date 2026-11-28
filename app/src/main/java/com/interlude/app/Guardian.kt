package com.interlude.app

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Keeps an eye on the guard. It shows the quiet "guarding" notification, and if Android switches
 * Accessibility off it tells you, so you are never guarded by accident without knowing.
 * (Android does not let any app turn Accessibility back on by itself.)
 */
object Guardian {
    const val CH_STATUS = "guard_status"
    const val CH_ALERT = "guard_alert"
    const val ID_STATUS = 9000
    const val ID_ALERT = 9001
    const val ACTION_WATCHDOG = "com.interlude.app.WATCHDOG"

    private const val CHECK_EVERY_MS = 15 * 60_000L
    private const val REPEAT_ALERT_MS = 3 * HOUR_MS
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    private const val PREFS = "guardian"
    private const val KEY_LAST_ALERT = "last_alert"

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH_STATUS) == null) {
            val ch = NotificationChannel(CH_STATUS, "Guard status", NotificationManager.IMPORTANCE_MIN)
            ch.description = "Shows while Interlude is on"
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
        if (nm.getNotificationChannel(CH_ALERT) == null) {
            val ch = NotificationChannel(CH_ALERT, "Guard stopped", NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "Tells you if Android turned Accessibility off for Interlude"
            nm.createNotificationChannel(ch)
        }
    }

    fun statusNotification(ctx: Context): Notification {
        ensureChannels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 2,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            FLAGS
        )
        val dismissed = PendingIntent.getBroadcast(ctx, 8, Intent(ctx, StatusDismissReceiver::class.java), FLAGS)
        return Notification.Builder(ctx, CH_STATUS)
            .setSmallIcon(R.drawable.ic_stat_interlude)
            .setContentTitle("Interlude is on")
            .setContentText("Tap to open")
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(open)
            // Android 14 and newer let people swipe this away even though it is "ongoing".
            // If that happens we are told here and put it straight back (see StatusDismissReceiver).
            .setDeleteIntent(dismissed)
            .build()
            .also { it.flags = it.flags or Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT }
    }

    /**
     * Puts the status notification back if the guard is running but the notification is gone.
     * It only shows while the guard is really on, so "Interlude is on" is never shown by mistake.
     */
    fun ensureStatus(ctx: Context, force: Boolean = false) {
        try {
            val service = GuardService.instance ?: return
            if (!Store.state.value.settings.keepAlive || !shouldBeOn()) {
                // Keep the notification honest: no consent, no groups, or keepAlive off means it must go.
                service.applyKeepAlive()
                return
            }
            val nm = ctx.getSystemService(NotificationManager::class.java)
            // force: the user just swiped it away, and Android may still list it for a moment.
            if (force || nm.activeNotifications.none { it.id == ID_STATUS }) service.applyKeepAlive()
        } catch (e: Exception) {
            // Best effort. The guard itself does not depend on the notification.
        }
    }

    fun cancelStatus(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).cancel(ID_STATUS)
    }

    /** The guard should be running when the user agreed and at least one group has apps. */
    fun shouldBeOn(): Boolean {
        val s = Store.state.value
        return s.consent && s.groups.any { it.apps.isNotEmpty() }
    }

    @SuppressLint("MissingPermission")
    private fun showAlert(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(KEY_LAST_ALERT, 0L) < REPEAT_ALERT_MS) return
        prefs.edit().putLong(KEY_LAST_ALERT, now).apply()
        ensureChannels(ctx)
        val pi = PendingIntent.getActivity(
            ctx, 3, Perms.accessibilityIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS
        )
        val text = "Interlude is not pausing your apps right now. Tap to turn Accessibility back on. " +
            "If you turned it off on purpose, swipe this away."
        val n = Notification.Builder(ctx, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_interlude)
            .setContentTitle("Interlude stopped")
            .setContentText("Tap to turn Accessibility back on")
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(ID_ALERT, n)
    }

    /** Called when the guard starts working again: hide the alert and let the next stop alert straight away. */
    fun clearAlert(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).cancel(ID_ALERT)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_LAST_ALERT, 0L).apply()
    }

    /** Alert if the guard should be on but Accessibility is off. */
    fun check(ctx: Context) {
        if (!shouldBeOn() || Perms.accessibilityEnabled(ctx)) {
            if (Perms.accessibilityEnabled(ctx)) clearAlert(ctx)
            return
        }
        showAlert(ctx)
    }

    private fun watchdogPending(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, 7001,
            Intent(ctx, WatchdogReceiver::class.java).setAction(ACTION_WATCHDOG),
            FLAGS
        )

    /** Wake up about every 15 minutes to check the guard is still on. */
    fun scheduleWatchdog(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + CHECK_EVERY_MS, watchdogPending(ctx))
    }
}

class WatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        Guardian.check(ctx)
        Guardian.ensureStatus(ctx)
        Guardian.scheduleWatchdog(ctx)
    }
}

/** Runs when the user swipes the "Interlude is on" notification away. It comes straight back. */
class StatusDismissReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        Guardian.ensureStatus(ctx, force = true)
    }
}
