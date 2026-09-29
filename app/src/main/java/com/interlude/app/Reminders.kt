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

/** Deadline reminders: an alarm per task, then a notification with Mark done and Snooze buttons. */
object Reminders {
    const val CHANNEL = "reminders"
    const val ACTION_ALARM = "com.interlude.app.REMINDER"
    const val ACTION_DONE = "com.interlude.app.REMINDER_DONE"
    const val ACTION_SNOOZE = "com.interlude.app.REMINDER_SNOOZE"
    const val EXTRA_ID = "task_id"
    const val EXTRA_MIN = "minutes"

    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Reminders for important tasks with deadlines"
            nm.createNotificationChannel(ch)
        }
    }

    private fun alarmPending(ctx: Context, id: Long): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_ALARM).putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(ctx, id.toInt() * 5, i, FLAGS)
    }

    private fun actionPending(ctx: Context, id: Long, slot: Int, action: String, min: Int): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_MIN, min)
        return PendingIntent.getBroadcast(ctx, id.toInt() * 5 + slot, i, FLAGS)
    }

    fun cancel(ctx: Context, id: Long) {
        ctx.getSystemService(AlarmManager::class.java).cancel(alarmPending(ctx, id))
    }

    fun dismiss(ctx: Context, id: Long) {
        ctx.getSystemService(NotificationManager::class.java).cancel(id.toInt())
    }

    /** (Re)schedules the alarm for one task, or cancels it if there is nothing to remind about. */
    fun schedule(ctx: Context, t: Task) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = alarmPending(ctx, t.id)
        val at = t.remindAt
        if (at == null || t.done || t.reminded || at <= System.currentTimeMillis()) {
            am.cancel(pi)
            return
        }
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

    /** After a reboot or update: re-arm future reminders and show any that were missed. */
    fun rescheduleAll(ctx: Context) {
        val now = System.currentTimeMillis()
        Store.state.value.tasks.forEach { t ->
            val at = t.remindAt
            if (t.cat == Cat.IMPORTANT && !t.done && !t.reminded && at != null && at <= now) fire(ctx, t.id)
            else schedule(ctx, t)
        }
    }

    fun fire(ctx: Context, id: Long) {
        val t = Store.taskById(id) ?: return
        if (t.done) return
        Store.markReminded(id)
        show(ctx, t)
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
