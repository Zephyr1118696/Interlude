package com.interlude.app

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telecom.TelecomManager

data class PermState(
    val accessibility: Boolean,
    val overlay: Boolean,
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val battery: Boolean
) {
    /** The two permissions without which the blocker cannot work. */
    val critical: Boolean get() = accessibility && overlay
    val all: Boolean get() = critical && notifications && exactAlarms && battery
}

object Perms {
    fun accessibilityEnabled(ctx: Context): Boolean {
        val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val cn = ComponentName(ctx, GuardService::class.java)
        return enabled.split(':').any {
            it.equals(cn.flattenToString(), ignoreCase = true) || it.equals(cn.flattenToShortString(), ignoreCase = true)
        }
    }

    fun overlayGranted(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    fun notificationsGranted(ctx: Context): Boolean =
        ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    fun exactAlarmsGranted(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() else true

    fun batteryExempt(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    fun snapshot(ctx: Context) = PermState(
        accessibility = accessibilityEnabled(ctx),
        overlay = overlayGranted(ctx),
        notifications = notificationsGranted(ctx),
        exactAlarms = exactAlarmsGranted(ctx),
        battery = batteryExempt(ctx)
    )

    fun criticalGranted(ctx: Context): Boolean = accessibilityEnabled(ctx) && overlayGranted(ctx)

    /* Intents that open the right Android settings page */

    fun accessibilityIntent() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun overlayIntent(ctx: Context) =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName))

    fun notificationSettingsIntent(ctx: Context) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)

    fun exactAlarmIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 31)
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))
        else appDetailsIntent(ctx)

    fun batteryIntent(ctx: Context) =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName))

    /** Android's full list of apps (not one app's page). The Restricted-settings menu is reached from here. */
    fun allAppsIntent() = Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS)

    fun batteryListIntent() = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun appDetailsIntent(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
}

/** The phone's default dialer, so Sleep mode can never cover it. Null if Android won't say. */
fun defaultDialerPackage(ctx: Context): String? =
    try { ctx.getSystemService(TelecomManager::class.java)?.defaultDialerPackage } catch (e: Exception) { null }
