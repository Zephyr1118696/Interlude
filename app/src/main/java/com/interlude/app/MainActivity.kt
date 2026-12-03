package com.interlude.app

import android.animation.ValueAnimator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.togetherWith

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
    // The tour: -1 means it is not showing. It starts by itself once, after the first-run setup, and can be replayed from Settings.
    var tourStep by rememberSaveable { mutableIntStateOf(-1) }
    var showWidgetsPopup by remember { mutableStateOf(false) }
    var dontShowWidgetsAgain by remember { mutableStateOf(false) }
    LaunchedEffect(st.setupDone, st.tourDone) {
        if (st.setupDone && !st.tourDone && tourStep < 0) {
            tab = 0
            tourStep = 0
        }
    }
    val targets = remember { TourTargets() }
    // System Back: close the tour, leave the permissions page, or return to the Dashboard before leaving the app.
    // The one registered last wins, so the tour is checked last.
    BackHandler(enabled = st.setupDone && !showPerms && tourStep < 0 && tab != 0) { tab = 0 }
    BackHandler(enabled = st.setupDone && showPerms) { showPerms = false }
    BackHandler(enabled = tourStep >= 0) { tourStep = -1; Store.setTourDone(true) }
    // Accessibility already on but no agreement yet (for example an earlier install): ask now.
    LaunchedEffect(perms.accessibility, st.consent, showPerms) {
        if (perms.accessibility && !st.consent && !showPerms) askConsent = true
    }
    // Suggest widgets once, after setup and the tour, unless the user opted out.
    LaunchedEffect(st.setupDone, st.tourDone, showPerms, tourStep) {
        if (st.setupDone && st.tourDone && !showPerms && tourStep < 0 && !Store.widgetsPopupDismissed()) {
            showWidgetsPopup = true
        }
    }

    InterludeTheme(effectivePalette(st), st.settings.mode, st.settings.font, st.settings.tickAnim) {
      CompositionLocalProvider(LocalTourTargets provides targets) {
        val c = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize(), color = c.background) {
            if (!st.setupDone) {
                // A new user: the guided setup. Skipping it, or finishing, marks it done.
                SetupFlow(perms, onRefresh = { localTick += 1 }, onFinished = { showPerms = false; Store.setSetupDone() })
            } else if (showPerms) {
                Box(Modifier.fillMaxSize().systemBarsPadding()) {
                    PermissionsScreen(perms, onRefresh = { localTick += 1 }, onDone = { showPerms = false })
                }
            } else {
              Box(Modifier.fillMaxSize()) {
                val tabs: List<Pair<String, ImageVector>> = listOf(
                    "Dashboard" to Icons.Filled.Home,
                    "Tasks" to Icons.Filled.List,
                    "Calendar" to Icons.Filled.DateRange,
                    "Apps" to Icons.Filled.Lock,
                    "Settings" to Icons.Filled.Settings
                )
                Scaffold(
                    // While the tour shows, the app behind it must not be reachable by TalkBack.
                    modifier = if (tourStep >= 0) Modifier.clearAndSetSemantics {} else Modifier,
                    containerColor = c.background,
                    bottomBar = {
                        NavigationBar(containerColor = c.surface) {
                            tabs.forEachIndexed { i, (label, icon) ->
                                NavigationBarItem(
                                    modifier = Modifier.tourTarget("tab$i").padding(horizontal = 4.dp),
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    icon = { Icon(icon, contentDescription = null) }, // the label below already names it
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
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
                    // With edge-to-edge, Android no longer resizes the window for the keyboard, so the screen
                    // must do it. consumeWindowInsets stops the bottom bar's height being counted twice.
                    Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                        if (askConsent && !st.consent) {
                            AccessibilityConsentDialog(
                                onAgree = { Store.setConsent(true); askConsent = false },
                                onDecline = { askConsent = false }
                            )
                        }
                        if (showWidgetsPopup) {
                            AlertDialog(
                                onDismissRequest = { showWidgetsPopup = false },
                                containerColor = c.surface,
                                title = { Text("Check out our widgets") },
                                text = {
                                    Column {
                                        Text("Add Interlude widgets to your home screen for quick access to your streak and app groups.", color = c.onSurfaceVariant)
                                        Spacer(Modifier.height(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(checked = dontShowWidgetsAgain, onCheckedChange = { dontShowWidgetsAgain = it })
                                            Spacer(Modifier.width(4.dp))
                                            Text("Don't show again", color = c.onSurfaceVariant)
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        if (dontShowWidgetsAgain) Store.setWidgetsPopupDismissed(true)
                                        showWidgetsPopup = false
                                    }) { Text("OK") }
                                }
                            )
                        }
                        androidx.compose.animation.AnimatedContent(
                            targetState = tab,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                val d = if (ValueAnimator.areAnimatorsEnabled()) 1 else 0
                                (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(80 * d)) { dir * it / 8 } +
                                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(60 * d))) togetherWith
                                    (androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(80 * d)) { -dir * it / 8 } +
                                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(60 * d)))
                            },
                            label = "tab"
                        ) { t ->
                            when (t) {
                                0 -> DashboardScreen(
                                    st,
                                    needsSetup = !perms.critical || !st.consent,
                                    onSetup = { showPerms = true },
                                    onOpenTasks = { tab = 1 },
                                    onOpenApps = { tab = 3 }
                                )
                                1 -> TasksScreen(st)
                                2 -> CalendarScreen(st)
                                3 -> AppsScreen(st)
                                else -> SettingsScreen(st, perms, onPermissions = { showPerms = true }, onTour = { tab = 0; tourStep = 0 })
                            }
                        }
                    }
                }
                if (tourStep >= 0) {
                    TourOverlay(
                        step = tourStep,
                        onStep = { tourStep = it },
                        onOpenTab = { tab = it },
                        onEnd = { tourStep = -1; Store.setTourDone(true) }
                    )
                }
              }
            }
        }
      }
    }
}
