@file:OptIn(ExperimentalMaterial3Api::class)

package com.interlude.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** A real contact address, shown in the privacy policy. Change it here if you publish under a different one. */
const val CONTACT_EMAIL = "dyniloaffy@gmail.com"

/** Shown before the user is sent to Android's Accessibility settings (Google Play's "prominent disclosure"). */
val DisclosureParagraphs: List<Pair<String, String>> = listOf(
    "What it uses" to "Interlude uses Android's Accessibility service for one thing: to notice when you open an app you chose to guard.",
    "What it can see" to "Only the name of the app that is on screen. It does not read what is on your screen, what you type, your messages or your passwords.",
    "How it is used" to "To show the pause window and to count how long you spend in the apps in your groups.",
    "Where it goes" to "Nowhere. It stays on your phone. Interlude has no accounts or analytics and shares nothing. The only network use is Google Play for optional tips.",
    "Your choice" to "You can turn it off any time in Android's Accessibility settings, or tap Withdraw consent in Interlude's Settings."
)

val PrivacySections: List<Pair<String, String>> = listOf(
    "Summary" to "Interlude is a screen-time tool. Everything it stores stays on your phone. It has no accounts, no ads and no analytics, and it does not send your data anywhere. The Play Store version uses Google Play Billing for optional tips, which needs network access; Interlude sends no personal data through it.",
    "What Interlude stores on your phone" to "Your tasks and their deadlines, the app groups you create (which apps are in them and their daily limits), how much time you spent in each group today, your streak, and your settings. This data is used only to run the app.",
    "Accessibility service" to "Interlude uses Android's Accessibility service only to detect which app is in front of your screen, so it can show its pause window and count your time in the apps you chose to guard. It does not read the content of your screen, what you type, your messages or your passwords. You must agree to this inside the app before it starts, and you can withdraw at any time in Settings or in Android's Accessibility settings.",
    "Other permissions" to "Display over other apps: shows the pause window on top of a guarded app. Notifications and alarms: deadline reminders, and a quiet status notification while the guard runs, which you can turn off in Settings. Battery optimization: keeps the app running in the background. Start-up: re-schedules reminders after a restart. Interlude lists the apps you can launch so you can choose which to guard. That list is not stored or sent anywhere.",
    "Donations" to "Donating is optional. If you choose to, Interlude opens a page outside the app, run by another company with its own privacy policy. Interlude does not process payments and never receives your payment details. The Supporter status is stored only on your phone.",
    "Sharing" to "Interlude does not collect your data, and does not sell, share or transfer it to anyone.",
    "Deleting your data" to "Use Settings > Clear everything, or uninstall the app. Because nothing is stored elsewhere, that removes all of it.",
    "Children" to "Interlude is not directed at children.",
    "Changes" to "If this policy changes, the new version will be shown in the app.",
    "Contact" to "Questions: $CONTACT_EMAIL"
)

/** The consent step. The user must tick the box and tap Agree before we open Android's settings. */
@Composable
fun AccessibilityConsentDialog(onAgree: () -> Unit, onDecline: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var checked by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = c.surface,
        title = { Text("Allow Interlude to see which app is open?") },
        text = {
            Column {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    DisclosureParagraphs.forEach { (head, body) ->
                        Text(head, fontWeight = FontWeight.SemiBold, color = c.onSurface, fontSize = 14.sp)
                        Text(body, color = c.onSurfaceVariant, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clickable { checked = !checked }.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = { checked = it })
                    Text("I understand and agree", color = c.onSurface, fontSize = 14.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = checked, onClick = onAgree) { Text("Agree and continue") }
        },
        dismissButton = { TextButton(onClick = onDecline) { Text("No thanks") } }
    )
}

@Composable
fun PrivacyDialog(onDismiss: () -> Unit, onAgree: () -> Unit = onDismiss, buttonLabel: String = "Close", requireScroll: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.surface
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Privacy policy", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
                Spacer(Modifier.height(8.dp))
                Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrivacySections.forEach { (head, body) ->
                        Column {
                            Text(head, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                            Text(body, color = c.onSurfaceVariant, fontSize = 14.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                val canAgree = !requireScroll || scroll.value >= scroll.maxValue
                if (!canAgree) {
                    Text("Scroll to the end to continue.", fontSize = 14.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                }
                Button(onClick = onAgree, enabled = canAgree, modifier = Modifier.fillMaxWidth()) { Text(buttonLabel) }
            }
        }
    }
}

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.surface
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("About Interlude", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
                Spacer(Modifier.height(8.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Version ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.SemiBold, color = c.onSurface)
                    Text("Interlude is an app blocker that slows you down instead of locking you out. When you open an app you chose to guard, a pause window appears with a countdown, your tasks and your time left for the day.", color = c.onSurfaceVariant, fontSize = 14.sp)
                    Text("Get your tasks done and the wait gets shorter. Everything stays on your phone: no account, no ads, no analytics.", color = c.onSurfaceVariant, fontSize = 14.sp)
                    Text("Features", fontWeight = FontWeight.SemiBold, color = c.onSurface)
                    Text("- Pause before guarded apps, grouped your way\n- Tasks shorten the wait; important tasks add time, optional ones don't\n- Daily limits per group, with time checks while in an app\n- Strict mode, streaks and Freeze\n- Deadlines and reminders with Mark done / Snooze\n- Calendar month view\n- Three home-screen widgets\n- Themes and fonts", color = c.onSurfaceVariant, fontSize = 14.sp)
                    Text("Made to be minimal: flat colors, one accent, no distractions.", color = c.onSurfaceVariant, fontSize = 14.sp)
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Close") }
            }
        }
    }
}
