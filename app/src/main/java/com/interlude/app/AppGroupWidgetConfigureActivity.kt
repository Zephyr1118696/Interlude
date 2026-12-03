package com.interlude.app

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Asks which app group the App usage widget shows, before the widget lands on the home screen.
 * The launcher starts this when the widget is added (android:configure in widget_app_group_small_info.xml);
 * the choice is remembered per widget id by [Store.setWidgetGroup]. Going back without a choice cancels
 * the widget, which is the point: the widget never appears showing a group nobody picked.
 */
class AppGroupWidgetConfigureActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // No widget id means there is nothing to configure.
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        Store.init(this)
        Store.ensureDay()
        setContent {
            val st by Store.state.collectAsState()
            InterludeTheme(effectivePalette(st), st.settings.mode, st.settings.font, st.settings.tickAnim) {
                val c = MaterialTheme.colorScheme
                Surface(Modifier.fillMaxSize(), color = c.background) {
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ScreenTitle("App usage widget", "Choose the group this widget shows.")
                        if (st.groups.isEmpty()) {
                            // Nothing to pick yet. Open the app to make a group and stay here for when the user returns.
                            Text(
                                "You have no app groups yet. Make one in Interlude, then come back to add the widget.",
                                fontSize = 14.sp, color = c.onSurfaceVariant
                            )
                            OutlinedButton(onClick = { startActivity(Intent(this@AppGroupWidgetConfigureActivity, MainActivity::class.java)) }) {
                                Text("Open Interlude")
                            }
                        } else {
                            st.groups.forEach { g -> GroupPickCard(g) { pick(widgetId, g.id) } }
                        }
                    }
                }
            }
        }
    }

    /** Saves the choice, draws the widget straight away, and lets the home screen place it. */
    private fun pick(widgetId: Int, groupId: Long) {
        Store.setWidgetGroup(widgetId, groupId)
        AppGroupSmallWidgetProvider.updateOne(this, AppWidgetManager.getInstance(this), widgetId)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}

/** One group you can tap: its name, and how much of today is left on the right. */
@Composable
private fun GroupPickCard(g: Group, onPick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    AppCard(Modifier.clickable(onClickLabel = "Show ${g.name} on the widget", role = Role.Button, onClick = onPick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                g.name, fontWeight = FontWeight.SemiBold, color = c.onSurface,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(usageLine(g), fontSize = 12.sp, color = c.onSurfaceVariant)
        }
    }
}

/** The grey line at the right of each group: time left, "Over the limit", or time used with no limit. */
private fun usageLine(g: Group): String {
    val limit = g.limitSec ?: return fmtUsed(g.usedSec) + " today"
    if (g.usedSec >= limit) return "Over the limit"
    return fmtHM(limit - g.usedSec) + " left"
}
