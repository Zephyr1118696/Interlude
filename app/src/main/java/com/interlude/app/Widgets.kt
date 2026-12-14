package com.interlude.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.ZoneId

/** The midnight wake-up every widget uses: the day has moved on, so each widget redraws itself. */
object Widgets {
    fun scheduleMidnight(ctx: Context, cls: Class<*>, action: String, code: Int) {
        try {
            val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 30_000L
            ctx.getSystemService(AlarmManager::class.java)
                .setAndAllowWhileIdle(AlarmManager.RTC, next, intent(ctx, cls, action, code))
        } catch (e: Exception) {
            // Best effort. The widget's periodic update and opening the app still move the day.
        }
    }

    fun cancelMidnight(ctx: Context, cls: Class<*>, action: String, code: Int) {
        try {
            ctx.getSystemService(AlarmManager::class.java).cancel(intent(ctx, cls, action, code))
        } catch (e: Exception) {
            // nothing to cancel
        }
    }

    private fun intent(ctx: Context, cls: Class<*>, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code,
            Intent(ctx, cls).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
