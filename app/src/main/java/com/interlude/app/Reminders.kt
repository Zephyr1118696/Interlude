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
import android.os.Build

/**
 * Task notifications. Each important task can have two alarms:
 * a deadline reminder (Mark done, Snooze) and a "time to start" notification at its start-by time (Mark done).
 */
object Reminders {
    const val CHANNEL = "reminders"
    const val ACTION_ALARM = "com.interlude.app.REMINDER"
    const val ACTION_START = "com.interlude.app.REMINDER_START"
    const val ACTION_DONE = "com.interlude.app.REMINDER_DONE"
    const val ACTION_SNOOZE = "com.interlude.app.REMINDER_SNOOZE"
    const val EXTRA_ID = "task_id"
    const val EXTRA_MIN = "minutes"

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    /** Request-code slot for the start alarm. Slots 0 to 3 are the deadline alarm and its three action buttons. */
    private const val SLOT_START = 4

    /** The start notification has its own id, so it never replaces the deadline reminder. */
    private const val START_NOTE_BASE = 1_000_000

    /** A reminder missed by more than this (phone off, for example) is dropped instead of shown late. */
    private const val MISSED_MS = 24L * 3_600_000L

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Deadline reminders and start-time notifications for important tasks"
            nm.createNotificationChannel(ch)
        }
    }

    private fun alarmPending(ctx: Context, id: Long): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_ALARM).putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(ctx, id.toInt() * 5, i, FLAGS)
    }

    private fun startAlarmPending(ctx: Context, id: Long): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_START).putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(ctx, id.toInt() * 5 + SLOT_START, i, FLAGS)
    }

    private fun actionPending(ctx: Context, id: Long, slot: Int, action: String, min: Int): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_MIN, min)
        return PendingIntent.getBroadcast(ctx, id.toInt() * 5 + slot, i, FLAGS)
    }

    fun cancel(ctx: Context, id: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(alarmPending(ctx, id))
        am.cancel(startAlarmPending(ctx, id))
    }

    /** Removes both of a task's notifications from the shade. */
    fun dismiss(ctx: Context, id: Long) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.cancel(id.toInt())
        nm.cancel(START_NOTE_BASE + id.toInt())
    }

    /** Sets an alarm at [at], exact if Android allows it, otherwise as close as it will allow. */
    private fun arm(am: AlarmManager, at: Long, pi: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** (Re)schedules both alarms for one task, or cancels them if there is nothing to remind about. */
    fun schedule(ctx: Context, t: Task) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()

        val deadlinePi = alarmPending(ctx, t.id)
        val at = t.remindAt
        if (at == null || t.done || t.reminded || at <= now) am.cancel(deadlinePi) else arm(am, at, deadlinePi)

        val startPi = startAlarmPending(ctx, t.id)
        val start = t.startBy
        if (t.cat != Cat.IMPORTANT || start == null || t.done || t.startNotified || start <= now) am.cancel(startPi)
        else arm(am, start, startPi)
    }

    /** After a reboot or update: re-arm future alarms and show any that were missed. */
    fun rescheduleAll(ctx: Context) {
        val now = System.currentTimeMillis()
        Store.state.value.tasks.forEach { t ->
            val at = t.remindAt
            if (t.cat == Cat.IMPORTANT && !t.done && !t.reminded && at != null && at <= now) {
                if (now - at <= MISSED_MS) fire(ctx, t.id) else Store.markReminded(t.id)
            }

            val start = t.startBy
            if (t.cat == Cat.IMPORTANT && !t.done && !t.startNotified && start != null && start <= now) {
                // Missed while the phone was off. Show it if it is recent, otherwise just drop it.
                if (now - start <= MISSED_MS) fireStart(ctx, t.id) else Store.markStartNotified(t.id)
            }
            schedule(ctx, t)
        }
    }

    /** The "time to start" notification. Shown once, at the task's start-by time. */
    fun fireStart(ctx: Context, id: Long) {
        val t = Store.taskById(id) ?: return
        if (t.done || t.startNotified) return
        if (!Perms.notificationsGranted(ctx)) {
            // Dropped on purpose: mark it handled so it is not retried on every start or reboot.
            Store.markStartNotified(id)
            return
        }
        Store.markStartNotified(id)
        showStart(ctx, t)
    }

    fun fire(ctx: Context, id: Long) {
        val t = Store.taskById(id) ?: return
        if (t.done) return
        if (!Perms.notificationsGranted(ctx)) {
            // Dropped on purpose: mark it handled so it is not retried on every start or reboot.
            Store.markReminded(id)
            return
        }
        Store.markReminded(id)
        show(ctx, t)
    }

    @SuppressLint("MissingPermission")
    private fun showStart(ctx: Context, t: Task) {
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            FLAGS
        )
        val now = System.currentTimeMillis()
        val text = t.name + "." + (if (t.due != null) " " + dueLabel(t, now) + "." else "")
        @Suppress("DEPRECATION")
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_interlude)
            .setContentTitle("Time to start")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, "Mark done", actionPending(ctx, t.id, 1, ACTION_DONE, 0))
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(START_NOTE_BASE + t.id.toInt(), n)
    }

    @SuppressLint("MissingPermission")
    private fun show(ctx: Context, t: Task) {
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            FLAGS
        )
        val text = t.name + ". " + dueLabel(t, System.currentTimeMillis()) + "."
        @Suppress("DEPRECATION")
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_interlude)
            .setContentTitle("Reminder")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, "Mark done", actionPending(ctx, t.id, 1, ACTION_DONE, 0))
            .addAction(0, "Snooze 10 min", actionPending(ctx, t.id, 2, ACTION_SNOOZE, 10))
            .addAction(0, "Snooze 1 h", actionPending(ctx, t.id, 3, ACTION_SNOOZE, 60))
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(t.id.toInt(), n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        val id = intent.getLongExtra(Reminders.EXTRA_ID, -1L)
        if (id < 0) return
        when (intent.action) {
            Reminders.ACTION_ALARM -> Reminders.fire(ctx, id)
            Reminders.ACTION_START -> Reminders.fireStart(ctx, id)
            Reminders.ACTION_DONE -> Store.setDone(ctx, id, true)
            Reminders.ACTION_SNOOZE -> {
                Store.snooze(ctx, id, intent.getIntExtra(Reminders.EXTRA_MIN, 10))
                Reminders.dismiss(ctx, id)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.init(ctx)
        Reminders.ensureChannel(ctx)
        Reminders.rescheduleAll(ctx)
        Guardian.ensureChannels(ctx)
        Guardian.scheduleWatchdog(ctx)
        Guardian.check(ctx)
    }
}
