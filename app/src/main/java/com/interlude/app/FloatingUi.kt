@file:OptIn(ExperimentalMaterial3Api::class)

package com.interlude.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class FloatParams(
    val mode: String = MODE_OPEN,
    val pkg: String = "",
    val groupId: Long = -1L,
    val mult: Int = 1,
    val launchId: Int = 0,
    val sinceCheck: Int = 0
)

@Composable
fun FloatingRoot(
    p: FloatParams,
    st: AppState,
    onContinue: (over: Boolean) -> Unit,
    onClose: () -> Unit,
    onFrozen: (Int) -> Unit
) {
    val g = st.groups.firstOrNull { it.id == p.groupId }
    if (g == null) {
        LaunchedEffect(p.launchId) { onClose() }
        return
    }
    val ctx = LocalContext.current
    key(p.launchId) {
        // A reminder comes first on a time check only: a custom line, or the default one about
        // how long the app has been used without closing. Empty means none.
        val reminder = if (p.mode == MODE_CHECKIN) {
            when (cleanReminder(g.reminder)) {
                "" -> null
                DEFAULT_REMINDER -> "You've been using ${g.name} for ${fmtSec(p.sinceCheck.coerceAtLeast(0))} nonstop"
                else -> cleanReminder(g.reminder)
            }
        } else null
        var stage by remember { mutableStateOf(if (reminder != null) 0 else 1) }
        // Nothing is on screen for the very first frame, so everything can animate in.
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val scrim by animateFloatAsState(if (entered) 0.6f else 0f, tween(250), label = "scrim")

        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim))) {
            AnimatedVisibility(
                visible = entered && stage == 0 && reminder != null,
                enter = fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.96f),
                exit = fadeOut(tween(180))
            ) {
                if (reminder != null) ReminderStage(reminder, st.settings.reminderAnim) { stage = 1 }
            }
            // The wait only starts once the card appears: its timer starts when the card is first shown.
            AnimatedVisibility(
                visible = entered && stage == 1,
                enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 16 }
            ) {
                if (p.mode == MODE_SLEEP) SleepCard(st, onContinue, onClose)
                else FloatingCard(p, g, st, onContinue, onClose, onFrozen)
            }
        }
    }
}

/** How long the reminder stays before the wait begins. */
private const val REMINDER_MS = 3000    

/**
 * The reminder the user wrote for the group: a short pause before the wait. It moves on by itself after about
 * three seconds, or sooner on a tap anywhere. A thin line empties to show the time left.
 */
@Composable
private fun ReminderStage(text: String, style: String, onDone: () -> Unit) {
    Box(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Continue") { onDone() },
        contentAlignment = Alignment.Center
    ) { ReminderCard(text, style, onDone) }
}

/**
 * The reminder card and its animation, without the full-screen frame, so Settings can show the same thing as a preview.
 * Runs once from the start; [onDone] is called when its time is up. Create it afresh (with a new key) to replay it.
 */
@Composable
fun ReminderCard(text: String, style: String, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    // The launcher icon is white on dark. Swap it on a light card, where white would be invisible.
    val iconRes = if (isDarkColors()) R.drawable.ic_launcher_foreground else R.drawable.ic_launcher_foreground_inverse
    val shape = RoundedCornerShape(24.dp)
    var running by remember { mutableStateOf(false) }
    var spinning by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var pulsed by remember { mutableStateOf(false) }
    var showContent by remember { mutableStateOf(false) }
    val spin by animateFloatAsState(if (spinning || expanded) 360f else 0f, tween(500, easing = LinearEasing), label = "spin")
    val pulse by animateFloatAsState(if (pulsed) 1.15f else 1f, tween(250, easing = LinearEasing), label = "pulse")
    val left by animateFloatAsState(if (running) 0f else 1f, tween(REMINDER_MS - 500, easing = LinearEasing), label = "reminder")
    val cardWidth by androidx.compose.animation.core.animateDpAsState(if (expanded) 420.dp else 160.dp, tween(300), label = "cardw")
    val corner by androidx.compose.animation.core.animateDpAsState(if (expanded) 24.dp else 80.dp, tween(300), label = "corner")
    val cardShape = RoundedCornerShape(corner)
    LaunchedEffect(Unit) {
        when (style) {
            "circle" -> { spinning = true; delay(500); expanded = true; running = true; showContent = true }
            "pulse" -> { pulsed = true; delay(500); expanded = true; running = true; showContent = true }
            "rectangle" -> { spinning = true; expanded = true; running = true; delay(500); showContent = true; spinning = false }
            else -> { expanded = true; running = true; showContent = true }
        }
        delay(REMINDER_MS.toLong() - 500)
        onDone()
    }
    if (style == "rectangle") {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(shape).background(c.background)
                .border(1.dp, c.outline, shape).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(72.dp).clip(androidx.compose.foundation.shape.CircleShape).rotate(spin)
            )
            AnimatedVisibility(visible = showContent, enter = fadeIn(tween(400)) + androidx.compose.animation.expandVertically(tween(400))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(16.dp))
                    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = c.onSurface, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(c.outline)) {
                        Box(Modifier.fillMaxWidth(left).fillMaxHeight().background(c.primary))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Tap to continue", fontSize = 12.sp, color = c.onSurfaceVariant)
                }
            }
        }
    } else {
        Column(
            Modifier.width(cardWidth).clip(cardShape).background(c.background)
                .border(1.dp, c.outline, cardShape).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(if (expanded) 72.dp else 96.dp).clip(androidx.compose.foundation.shape.CircleShape).rotate(spin).scale(pulse)
            )
            AnimatedVisibility(visible = expanded, enter = fadeIn(tween(300)) + androidx.compose.animation.expandVertically(tween(300))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(16.dp))
                    Text(text, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = c.onSurface, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(c.outline)) {
                        Box(Modifier.fillMaxWidth(left).fillMaxHeight().background(c.primary))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Tap to continue", fontSize = 12.sp, color = c.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * The sleep screen (Sleep mode, Block): dim and calm. It is always dark, whatever the app's theme, because it is for the night.
 * "Back to sleep" goes home. "Open anyway" starts a long wait (set in Settings), then the app opens and the streak breaks.
 * Every time one of the group's apps opens, this comes back.
 */
@Composable
private fun SleepCard(st: AppState, onContinue: (Boolean) -> Unit, onClose: () -> Unit) {
    val now = rememberNow()
    val total = st.settings.sleepWaitSec.coerceAtLeast(1)
    var waiting by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(total) }
    LaunchedEffect(waiting) {
        if (waiting) {
            left = total
            while (left > 0) {
                delay(1000)
                left -= 1
            }
        }
    }
    val ready = waiting && left <= 0
    val ink = Color(0xFFECEBE6)
    val muted = Color(0xFF8E8D88)
    val bg = Color(0xFF0E0E10)
    val track = Color(0xFF2A2A2D)
    val light = Color(0xFFCFCEC8)

    Box(
        Modifier.fillMaxSize().background(bg.copy(alpha = 0.96f)).systemBarsPadding().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!waiting) {
                Text(Schedule.timeText(now), fontSize = 48.sp, fontWeight = FontWeight.Bold, color = ink)
                Spacer(Modifier.height(8.dp))
                Text("Time to sleep", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = ink)
                Text("Wake time " + Sleep.timeText(st.settings.wakeMin), fontSize = 14.sp, color = muted)
            } else {
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val sw = 6.dp.toPx()
                        val topLeft = Offset(sw / 2, sw / 2)
                        val arc = Size(size.width - sw, size.height - sw)
                        drawArc(track, -90f, 360f, false, topLeft, arc, style = Stroke(sw))
                        drawArc(light, -90f, 360f * left / total, false, topLeft, arc, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text("$left", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ink)
                }
                Spacer(Modifier.height(8.dp))
                Text(if (ready) "Ready" else "Opening in ${left}s", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = ink)
                Text("This breaks your streak.", fontSize = 14.sp, color = muted)
            }
            Spacer(Modifier.height(28.dp))
            Button(onClick = onClose, colors = ButtonDefaults.buttonColors(containerColor = light, contentColor = bg)) {
                Text("Back to sleep")
            }
            Spacer(Modifier.height(8.dp))
            when {
                ready -> TextButton(onClick = { onContinue(false) }) { Text("Open", color = ink) }
                waiting -> TextButton(onClick = { waiting = false }) { Text("Cancel", color = muted) }
                else -> TextButton(onClick = { waiting = true }) { Text("Open anyway", color = muted) }
            }
        }
    }
}

/** Countdown ring. Flat: a thin track and one accent arc. */
@Composable
private fun Ring(progress: Float, label: String, small: Boolean) {
    val c = MaterialTheme.colorScheme
    val animated by animateFloatAsState(progress, animationSpec = tween(1000, easing = LinearEasing), label = "ring")
    Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 6.dp.toPx()
            val tl = Offset(sw / 2, sw / 2)
            val sz = Size(size.width - sw, size.height - sw)
            drawArc(c.outline, -90f, 360f, false, topLeft = tl, size = sz, style = Stroke(sw))
            drawArc(c.primary, -90f, 360f * animated, false, topLeft = tl, size = sz, style = Stroke(sw, cap = StrokeCap.Round))
        }
        Text(label, fontSize = if (small) 28.sp else 48.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.clip(shape).background(c.surface).border(1.dp, c.outline, shape).padding(12.dp)) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
        Text(label, fontSize = 12.sp, color = c.onSurfaceVariant)
    }
}

@Composable
private fun FloatingCard(
    p: FloatParams,
    g: Group,
    st: AppState,
    onContinue: (Boolean) -> Unit,
    onClose: () -> Unit,
    onFrozen: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val dark = isDarkColors()
    val now = rememberNow()
    val appName = remember(p.pkg) { appLabel(ctx, p.pkg) }

    val mode = p.mode
    val blocked = mode == MODE_BLOCKED
    val timesUp = mode == MODE_TIMESUP
    val waiting = !blocked && !timesUp
    // Was the group already over its limit when this window opened?
    val over = remember(p.launchId) { mode == MODE_OPEN && g.isOver }

    /*
     * The wait: base seconds, plus seconds for each task that is adding time, times any doubling.
     * Tasks are judged at the moment the window opened, so a task whose time passes mid-wait
     * does not stretch a countdown you are already watching.
     */
    val openedAt = remember(p.launchId) { System.currentTimeMillis() }
    val raw = st.rawWaitSec(g, openedAt)
    val total = minOf(MAX_WAIT, raw * p.mult)
    var elapsed by remember { mutableIntStateOf(0) }
    val totalNow by rememberUpdatedState(total)
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsed = minOf(elapsed + 1, totalNow)
        }
    }
    LaunchedEffect(total) { if (elapsed > total) elapsed = total }
    val el = minOf(elapsed, total)
    val rem = maxOf(0, total - el)
    val ready = rem == 0
    val counted = st.countedTasks(openedAt).size
    // Today's list: routines that don't come up today are left out.
    val listedTasks = st.tasks.filter { Schedule.listedToday(it, openedAt) }
    val per = g.perTaskSec * p.mult

    var showAdd by remember { mutableStateOf(false) }
    var showFreeze by remember { mutableStateOf(false) }
    var showTasks by remember { mutableStateOf(false) }
    LaunchedEffect(waiting) {
        if (waiting) { delay(1000); showTasks = true } else showTasks = false
    }

    val remaining = g.remainingSec
    val limit = g.limitSec
    val cardShape = RoundedCornerShape(24.dp)

    // The dark scrim behind the card is drawn by FloatingRoot, so it stays put while the stages change.
    // Cap the card's width at its own height so it stays card-shaped on wide screens.
    BoxWithConstraints(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight().widthIn(max = maxHeight)
                .clip(cardShape).background(c.background).border(1.dp, c.outline, cardShape)
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp)
            ) {
                /* Header */
                Text(
                    when (mode) {
                        MODE_CHECKIN -> "Time check"
                        MODE_BLOCKED -> "Blocked for today"
                        MODE_TIMESUP -> "Time's up"
                        else -> "Pause before opening"
                    },
                    fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    when (mode) {
                        MODE_CHECKIN ->
                            if (limit == null) "You've used ${fmtUsed(g.usedSec)} in ${g.name} today."
                            else "You've used ${fmtUsed(g.usedSec)} of ${fmtHM(limit)} in ${g.name} today."
                        MODE_BLOCKED -> "You used all your ${g.name} time today. $appName is blocked until tomorrow."
                        MODE_TIMESUP -> "You used all your ${g.name} time today, so $appName was closed. " +
                            (if (g.strict) "It stays blocked until tomorrow." else "Opening it again breaks your streak.")
                        else -> "You opened $appName."
                    },
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
                // Sleep mode, Count double: say so, so the faster clock isn't a surprise.
                if (g.sleep == Sleep.Mode.DOUBLE && !Sleep.exempt(p.pkg, defaultDialerPackage(ctx), ctx.packageName) &&
                    Sleep.isActive(st.settings.sleepPlan(), openedAt)
                ) {
                    Spacer(Modifier.height(4.dp))
                    Text("Sleep time: your time here counts double.", fontSize = 14.sp, color = c.onSurfaceVariant)
                }

                /* Countdown */
                if (waiting) {
                    Spacer(Modifier.height(24.dp))
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Ring(
                            progress = if (total > 0) el.toFloat() / total.toFloat() else 1f,
                            label = if (ready) "\u2713" else fmtClock(rem),
                            small = !ready && rem >= 60
                        )
                        Spacer(Modifier.height(8.dp))
                        val b = g.baseSec
                        val pt = g.perTaskSec
                        var calc = "${b}s base"
                        if (counted > 0) calc += " + ${plural(counted, "task")} \u00d7 ${pt}s"
                        calc += " = ${raw}s"
                        if (p.mult > 1) {
                            calc += ", \u00d7 ${p.mult} = ${fmtSec(raw * p.mult)}"
                            if (raw * p.mult > MAX_WAIT) calc += " (capped at ${fmtSec(MAX_WAIT)})"
                        }
                        Text(calc, fontSize = 14.sp, color = c.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                    }
                }

                /* Warning */
                val warn: Pair<String, Boolean>? = when {
                    blocked -> "Strict blocking is on. You can use ${g.name} again tomorrow." to true
                    mode == MODE_OPEN && over -> "You're over your daily limit. Opening now breaks your streak and the wait is \u00d7${p.mult}." to true
                    mode == MODE_CHECKIN && g.isOver -> "You're over your daily limit for ${g.name}." to true
                    waiting && remaining != null && remaining > 0L && remaining <= 600L ->
                        "${fmtHM(remaining)} left for ${g.name} today. The app closes when it runs out." to false
                    else -> null
                }
                if (warn != null) {
                    val t = tone(if (warn.second) "bad" else "warn", dark)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        warn.first,
                        fontSize = 14.sp,
                        color = t.fg,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.bg).padding(12.dp)
                    )
                }

                /* Tasks: the mechanism to shorten the wait, shown right after the countdown. */
                androidx.compose.animation.AnimatedVisibility(visible = waiting && showTasks, enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(400)) + androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(400))) {
                    Spacer(Modifier.height(12.dp))
                    AppCard {
                        Column {
                            Text(
                                if (counted > 0) "Finish a task to cut ${per}s off the wait"
                                else if (listedTasks.isNotEmpty()) "No tasks are adding time" else "No tasks yet",
                                fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface
                            )
                            Spacer(Modifier.height(12.dp))
                            val list = rememberPriorityOrdered(listedTasks)
                            if (list.isEmpty()) {
                                Text("With no tasks, the wait is just the base time.", fontSize = 14.sp, color = c.onSurfaceVariant)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    list.take(6).forEach { t ->
                                        key(t.id) {
                                            Box(Modifier.glide()) {
                                                TaskRow(
                                                    task = t, now = now, colors = mainTaskColors(),
                                                    onToggle = { Store.toggleTask(ctx, t.id) },
                                                    note = when {
                                                        t.done -> null
                                                        t.cat == Cat.OPTIONAL -> null
                                                        else -> Schedule.countsFrom(t, openedAt)?.let { "Adds time from " + fmtAbs(it, openedAt) }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                if (list.size > 6) {
                                    Spacer(Modifier.height(8.dp))
                                    Text("+ ${list.size - 6} more in Tasks", fontSize = 14.sp, color = c.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                if (showAdd) "Hide" else "Add a task",
                                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = linkColor(paletteOf(effectivePalette(st)), dark),
                                modifier = Modifier.clickable { showAdd = !showAdd }.padding(vertical = 8.dp)
                            )
                            if (showAdd) {
                                AddTaskForm(listOf(Cat.IMPORTANT, Cat.OPTIONAL), mainFormColors()) { name, cat, plan ->
                                    Store.addTask(ctx, name, cat, plan.due, plan.remindMin, plan.startBy, plan.routineAt, plan.repeatMask)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "A new important task adds ${per}s to the wait. An optional task adds nothing.",
                                    fontSize = 14.sp, color = c.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                /* Time left today */
                Spacer(Modifier.height(16.dp))
                AppCard {
                    Column {
                        Text(
                            when {
                                limit == null -> fmtUsed(g.usedSec)
                                remaining == 0L -> "0 min"
                                else -> fmtHM(remaining ?: 0L)
                            },
                            fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.onSurface
                        )
                        Text(
                            when {
                                limit == null -> "used today in ${g.name} (no limit)"
                                else -> "left today in ${g.name}. Used ${fmtUsed(g.usedSec)} of ${fmtHM(limit)}."
                            },
                            fontSize = 14.sp, color = c.onSurfaceVariant
                        )
                        if (limit != null) {
                            Spacer(Modifier.height(12.dp))
                            UsageBar(g.usedSec.toFloat() / limit.toFloat(), remaining == 0L, usageTrack(), graphicAccent(), c.error)
                        }
                    }
                }

                /* Streak and tasks */
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat(
                        st.streak.current.toString(),
                        if (st.streak.brokenToday) "day streak (broken today)" else "day streak",
                        Modifier.weight(1f)
                    )
                    Stat("${listedTasks.count { it.done }}/${listedTasks.size}", "tasks done", Modifier.weight(1f))
                }

            }

            /* Buttons */
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.outline))
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (waiting) {
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                        Text("Close $appName")
                    }
                    OutlinedButton(
                        onClick = { onContinue(over) },
                        enabled = ready,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (ready) (if (mode == MODE_CHECKIN) "Keep using $appName" else "Open $appName")
                            else "Open $appName in ${fmtSec(rem)}"
                        )
                    }
                } else {
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("OK") }
                }
                if (!timesUp) {
                    TextButton(onClick = { showFreeze = true }) {
                        Text("Freeze interruptions", color = c.onSurfaceVariant, fontSize = 14.sp)
                    }
                }
            }
        }
    }

    if (showFreeze) {
        FreezeDialog(st.streak, onDismiss = { showFreeze = false }, onConfirm = { mins -> showFreeze = false; onFrozen(mins) })
    }
}
