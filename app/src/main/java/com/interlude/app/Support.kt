@file:OptIn(ExperimentalMaterial3Api::class)

package com.interlude.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Two ways to tip, chosen by build:
 *  - Default build (direct APK): an outside donation link. Fill in DONATE_URL.
 *  - Play build (`-PplayBuild=true`): in-app tips through Google Play Billing (see Billing.kt).
 * It is chosen when you build, NOT read from where the app was installed.
 */
val SHOW_DONATE_LINK: Boolean = !BuildConfig.PLAY_BUILD

/** TODO: paste your donation page here (Ko-fi, PayPal.me, GCash link page, etc.). Leave empty until it exists. */
const val DONATE_URL = ""

fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // no browser installed
    }
}

@Composable
fun SupporterBadge() {
    Box(Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text("Supporter", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
fun SupportCard(st: AppState) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var confirm by remember { mutableStateOf(false) }

    AppCard {
        Column {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Support Interlude", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
                if (st.supporter) SupporterBadge()
            }
            Spacer(Modifier.height(4.dp))
            if (st.supporter) {
                Text(
                    "Thank you. Your Supporter badge and the Olive and Sand themes are on.",
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { Store.setSupporter(false) }) { Text("Remove supporter status") }
            } else {
                Text(
                    "Interlude is free. A tip helps me keep working on it. Supporters get a badge and two more themes: Olive and Sand.",
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                if (SHOW_DONATE_LINK) {
                    // Without a real donation page there is nothing to donate to, so no trust-based unlock either.
                    if (DONATE_URL.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { openUrl(ctx, DONATE_URL) }) { Text("Donate") }
                            OutlinedButton(onClick = { confirm = true }) { Text("I've donated") }
                        }
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Text("The donation link is not set up yet.", fontSize = 14.sp, color = c.onSurfaceVariant)
                    }
                } else {
                    PlayTipsRow()
                }
            }
        }
    }

    if (confirm && SHOW_DONATE_LINK && DONATE_URL.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = c.surface,
            title = { Text("Thank you!") },
            text = {
                Text(
                    "This turns on the Supporter badge and extra themes on this phone. It works on trust, so only tap it if you have donated.",
                    color = c.onSurfaceVariant
                )
            },
            confirmButton = { TextButton(onClick = { Store.setSupporter(true); confirm = false }) { Text("Unlock") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

/** Play Store build only: a row of tip amounts bought through Google Play Billing. */
@Composable
private fun PlayTipsRow() {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val ready by Billing.ready.collectAsState()
    val tips by Billing.tips.collectAsState()

    if (!ready) {
        Text("Loading tip options\u2026", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    if (tips.isEmpty()) {
        Text(
            "Tips are not set up in the Play Store yet.",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(tips, key = { it.productId }) { tip ->
            OutlinedButton(onClick = { activity?.let { Billing.launchPurchase(it, tip.productId) } }) {
                Text(tip.price)
            }
        }
    }
}
