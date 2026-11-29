@file:OptIn(ExperimentalMaterial3Api::class)

package com.interlude.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        try {
            startActivity(Perms.appDetailsIntent(this))
        } catch (e2: Exception) {
            // nothing else we can open
        }
    }
}

@Composable
private fun PermCard(
    title: String,
    required: Boolean,
    granted: Boolean,
    why: String,
    steps: String?,
    actionLabel: String,
    onAction: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    val dark = isDarkColors()
    AppCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface, modifier = Modifier.weight(1f))
                val t = tone(if (granted) "ok" else if (required) "warn" else "neutral", dark)
                Box(Modifier.clip(RoundedCornerShape(50)).background(t.bg).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(
                        if (granted) "On" else if (required) "Required" else "Optional",
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.fg
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(why, fontSize = 14.sp, color = c.onSurfaceVariant)
            if (steps != null && !granted) {
                Spacer(Modifier.height(4.dp))
                Text(steps, fontSize = 14.sp, color = c.onSurface)
            }
            if (!granted) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun PermissionsScreen(perms: PermState, onRefresh: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val st by Store.state.collectAsState()
    var showConsent by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var privacyAgreed by rememberSaveable { mutableStateOf(false) }
    var askedNotif by remember { mutableStateOf(false) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefresh() }

    // Accessibility is only offered after the privacy policy has been read to the end and agreed.
    fun openAccessibility() {
        when {
            st.consent -> ctx.open(Perms.accessibilityIntent())
            privacyAgreed -> showConsent = true
            else -> showPrivacy = true
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle(
            "Set up Interlude",
            "Interlude pauses other apps, so Android asks for a few permissions. The first two are required. Turn each one on, then come back here."
        )
        Spacer(Modifier.height(16.dp))

        PermCard(
            title = "1. Accessibility",
            required = true,
            granted = perms.accessibility && st.consent,
            why = "Lets Interlude see which app is open, so it can show the pause window and count your time. It does not read your screen or what you type. You read and agree first.",
            steps = "After you agree: open Installed apps (or Downloaded apps), tap Interlude, turn it on, and confirm.",
            actionLabel = if (st.consent) "Open Accessibility settings" else "Read and agree",
            onAction = { openAccessibility() }
        )
        Spacer(Modifier.height(12.dp))

        PermCard(
            title = "2. Display over other apps",
            required = true,
            granted = perms.overlay,
            why = "Lets the pause window show on top of the app you opened.",
            steps = "Turn on Allow display over other apps.",
            actionLabel = "Open overlay settings",
            onAction = { ctx.open(Perms.overlayIntent(ctx)) }
        )
        Spacer(Modifier.height(12.dp))

        PermCard(
            title = "3. Notifications",
            required = false,
            granted = perms.notifications,
            why = "For deadline reminders with Mark done and Snooze buttons.",
            steps = null,
            actionLabel = "Allow notifications",
            onAction = {
                if (Build.VERSION.SDK_INT >= 33 && !askedNotif) {
                    askedNotif = true
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    ctx.open(Perms.notificationSettingsIntent(ctx))
                }
            }
        )
        Spacer(Modifier.height(12.dp))

        PermCard(
            title = "4. Alarms and reminders",
            required = false,
            granted = perms.exactAlarms,
            why = "Reminders arrive at the exact minute, not a few minutes late.",
            steps = "Turn on Allow setting alarms and reminders.",
            actionLabel = "Open alarm settings",
            onAction = { ctx.open(Perms.exactAlarmIntent(ctx)) }
        )
        Spacer(Modifier.height(12.dp))

        PermCard(
            title = "5. Battery",
            required = false,
            granted = perms.battery,
            why = "Many phones stop background apps to save power. Without this, Interlude can stop working after a while.",
            steps = "Choose Allow, or set Interlude to Unrestricted.",
            actionLabel = "Allow in background",
            onAction = {
                try {
                    ctx.startActivity(Perms.batteryIntent(ctx))
                } catch (e: Exception) {
                    ctx.open(Perms.batteryListIntent())
                }
            }
        )
        Spacer(Modifier.height(12.dp))

        AppCard {
            Column {
                Text("Xiaomi, Oppo, Vivo, Huawei, Samsung", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                Spacer(Modifier.height(4.dp))
                Text(
                    "These phones have their own battery manager. In Interlude's app settings, allow Auto-start (or Run in background) and set Battery to Unrestricted. Android does not let us check this, so it never shows as on.",
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { ctx.open(Perms.appDetailsIntent(ctx)) }) { Text("Open app settings") }
            }
        }
        Spacer(Modifier.height(12.dp))

        RestrictedHelp(
            onOpenAccessibility = { openAccessibility() },
            onOpenApps = { ctx.open(Perms.allAppsIntent()) }
        )

        Spacer(Modifier.height(24.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text(if (perms.critical) "Done" else "Skip for now")
        }
        if (!perms.critical) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Interlude does not work without the first two. You can come back from Settings.",
                fontSize = 14.sp, color = c.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showPrivacy) {
        PrivacyDialog(
            onDismiss = { showPrivacy = false },
            onAgree = { showPrivacy = false; privacyAgreed = true; showConsent = true },
            buttonLabel = "Agree",
            requireScroll = true
        )
    }

    if (showConsent) {
        AccessibilityConsentDialog(
            onAgree = {
                Store.setConsent(true)
                showConsent = false
                if (!perms.accessibility) ctx.open(Perms.accessibilityIntent())
                onRefresh()
            },
            onDecline = { showConsent = false }
        )
    }
}

/**
 * Help for Android 13 and newer, which blocks Accessibility for apps installed from a file until the user allows it.
 * The "Allow restricted settings" menu only appears after Android has blocked the user once, and it can be missing if App info is
 * reached through a link from inside the app. So the steps send people to Android's own list of apps, not to this app's page.
 */
@Composable
fun RestrictedHelp(onOpenAccessibility: () -> Unit, onOpenApps: () -> Unit) {
    val c = MaterialTheme.colorScheme
    AppCard {
        Column {
            Text("Accessibility won't turn on?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "On Android 13 and newer, an app installed from a file is blocked until you allow it. Android 12 and older don't need this.",
                fontSize = 14.sp, color = c.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            listOf(
                "Open Accessibility and tap Interlude's switch once. Android shows a Restricted setting message. Close it.",
                "Open Apps in Settings and choose Interlude from the list.",
                "Tap the three dots at the top right, then Allow restricted settings.",
                "Go back to Accessibility and turn Interlude on."
            ).forEachIndexed { i, text ->
                Row(Modifier.padding(bottom = 6.dp)) {
                    Text("${i + 1}", fontSize = 14.sp, color = c.onSurfaceVariant, modifier = Modifier.width(22.dp))
                    Text(text, fontSize = 14.sp, color = c.onSurface)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenAccessibility) { Text("Accessibility") }
                OutlinedButton(onClick = onOpenApps) { Text("Apps in Settings") }
            }
        }
    }
}
