package com.interlude.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

class MainActivity : ComponentActivity() {

    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        Reminders.ensureChannel(this)
        Reminders.rescheduleAll(this)
        Guardian.ensureChannels(this)
        Guardian.scheduleWatchdog(this)
        if (!SHOW_DONATE_LINK) Billing.start(this)
        setContent { InterludeRoot(resumeTick.intValue) }
    }

    override fun onDestroy() {
        if (!SHOW_DONATE_LINK) Billing.end()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        Store.ensureDay()
        Guardian.check(this)
        Guardian.ensureStatus(this)
        // Returning from an Android settings page: re-check the permissions.
        resumeTick.intValue = resumeTick.intValue + 1
    }
}

@Composable
fun InterludeRoot(resumeTick: Int) {
    val st by Store.state.collectAsState()
    val ctx = LocalContext.current
    var localTick by remember { mutableIntStateOf(0) }
    val perms = remember(resumeTick, localTick) { Perms.snapshot(ctx) }
    var showPerms by rememberSaveable { mutableStateOf(!Perms.criticalGranted(ctx)) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var askConsent by remember { mutableStateOf(false) }
    // Accessibility already on but no agreement yet (for example an earlier install): ask now.
    LaunchedEffect(perms.accessibility, st.consent, showPerms) {
        if (perms.accessibility && !st.consent && !showPerms) askConsent = true
    }

    InterludeTheme(effectivePalette(st), st.settings.mode, st.settings.font) {
        val c = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize(), color = c.background) {
            if (showPerms) {
                Box(Modifier.fillMaxSize().systemBarsPadding()) {
                    PermissionsScreen(perms, onRefresh = { localTick += 1 }, onDone = { showPerms = false })
                }
            } else {
                val tabs: List<Pair<String, ImageVector>> = listOf(
                    "Dashboard" to Icons.Filled.Home,
                    "Tasks" to Icons.Filled.Check,
                    "Calendar" to Icons.Filled.DateRange,
                    "Apps" to Icons.Filled.Lock,
                    "Settings" to Icons.Filled.Settings
                )
                Scaffold(
                    containerColor = c.background,
                    bottomBar = {
                        NavigationBar(containerColor = c.surface) {
                            tabs.forEachIndexed { i, (label, icon) ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Visible,
                                            textAlign = TextAlign.Center
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = c.primary,
                                        selectedTextColor = c.primary,
                                        indicatorColor = c.primary.copy(alpha = 0.16f),
                                        unselectedIconColor = c.onSurfaceVariant,
                                        unselectedTextColor = c.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).fillMaxSize()) {
                        if (askConsent && !st.consent) {
                            AccessibilityConsentDialog(
                                onAgree = { Store.setConsent(true); askConsent = false },
                                onDecline = { askConsent = false }
                            )
                        }
                        when (tab) {
                            0 -> DashboardScreen(st, needsSetup = !perms.critical || !st.consent, onSetup = { showPerms = true })
                            1 -> TasksScreen(st)
                            2 -> CalendarScreen(st)
                            3 -> AppsScreen(st)
                            else -> SettingsScreen(st, perms, onPermissions = { showPerms = true })
                        }
                    }
                }
            }
        }
    }
}
