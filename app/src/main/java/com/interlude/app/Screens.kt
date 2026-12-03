@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.interlude.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun Gap(h: Int) {
    Spacer(Modifier.height(h.dp))
}

@Composable
internal fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
}

/* =====================================================================
   Dashboard
   ===================================================================== */

@Composable
private fun StatusPill(text: String, kind: String) {
    val t = tone(kind, isDarkColors())
    Box(Modifier.clip(RoundedCornerShape(50)).background(t.bg).padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.fg)
    }
}

/**
 * The Dashboard: mostly graphics. What goes where is decided in [DashboardModel] (tested); this only draws it.
 * Tapping the task ring opens Tasks, and tapping a group opens Apps.
 */
@Composable
fun DashboardScreen(
    st: AppState,
    needsSetup: Boolean,
    onSetup: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenApps: () -> Unit
) {
    val ctx = LocalContext.current
    val now = rememberNow()
    var showFreeze by remember { mutableStateOf(false) }
    val frozen = st.freezeUntil > now
    val c = MaterialTheme.colorScheme
    val dark = isDarkColors()
    val tc = mainTaskColors()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Dashboard", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.onBackground, modifier = Modifier.semantics { heading() })
                Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM")), fontSize = 14.sp, color = c.onSurfaceVariant)
            }
            if (!frozen && !needsSetup) OutlinedButton(onClick = { showFreeze = true }) { Text("Freeze") }
        }
        if (!frozen && !needsSetup) {
            Text(
                "Skips pauses \u00b7 resets your streak.",
                fontSize = 12.sp, color = c.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Gap(12)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                needsSetup -> StatusPill("Guard off", "warn")
                frozen -> {
                    val t = tone("", dark)
                    Box(
                        Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).background(t.bg)
                            .clickable(onClickLabel = "Unfreeze") { Store.unfreeze() }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("Frozen \u00b7 " + fmtDuration(st.freezeUntil - now) + " left", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.fg)
                    }
                }
                st.groups.any { it.strict && it.isOver } -> StatusPill("Blocked until tomorrow", "bad")
                else -> StatusPill("Guard on", "ok")
            }
            if (st.supporter) SupporterBadge()
        }

        if (needsSetup) {
            Gap(16)
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = c.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Setup needed", fontWeight = FontWeight.SemiBold, color = c.onSurface)
                        Text(
                            "Turn on Accessibility and Display over other apps so Interlude can pause your apps.",
                            fontSize = 14.sp, color = c.onSurfaceVariant
                        )
                    }
                }
            }
            Gap(8)
            Button(onClick = onSetup, modifier = Modifier.fillMaxWidth()) { Text("Turn on permissions") }
        }

        /* Today: tasks card */
        Gap(24)
        SectionTitle("Today")
        Gap(12)
        val ring = DashboardModel.tasks(st.tasks, now)
        // Adding time: amber on the neutral Mono theme, the theme accent otherwise.
        val counting = if (effectivePalette(st) == "mono") graphicWarn(dark) else c.secondary
        AppCard(Modifier.tourTarget("ring")) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TaskRing(ring, counting, Modifier.size(128.dp))
                    Spacer(Modifier.width(16.dp))
                    RingStatus(ring, tc, Modifier.weight(1f)) { Store.toggleTask(ctx, it.id) }
                }
                Gap(12)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    FlowRow(
                        Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (ring.total > 0) {
                            LegendDot(c.primary, "Done")
                            LegendDot(counting, "Adding time")
                            LegendDot(c.outline, "Later")
                        }
                    }
                    TextButton(onClick = onOpenTasks) { Text("All tasks \u203a") }
                }
            }
        }

        /* App groups */
        Gap(24)
        SectionTitle("App usage")
        Gap(12)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (st.groups.isEmpty()) {
                AppCard {
                    Column {
                        Text("No groups yet. Pick the apps you want to slow down.", fontSize = 14.sp, color = c.onSurface)
                        Gap(12)
                        OutlinedButton(onClick = onOpenApps, modifier = Modifier.fillMaxWidth()) {
                            Text("Create your first group")
                        }
                    }
                }
            }
            st.groups.forEach { g ->
                AppCard {
                    Column {
                        Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Open apps") { onOpenApps() }, verticalAlignment = Alignment.CenterVertically) {
                            Text(g.name, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text(fmtSec(st.rawWaitSec(g, now)) + " wait", fontSize = 12.sp, color = c.onSurfaceVariant)
                            Spacer(Modifier.weight(1f))
                            val limit = g.limitSec
                            when {
                                limit == null -> Text(fmtUsed(g.usedSec), fontSize = 12.sp, color = c.onSurfaceVariant)
                                g.isOver -> {
                                    val t = tone("bad", dark)
                                    Box(Modifier.clip(RoundedCornerShape(50)).background(t.bg).padding(horizontal = 12.dp, vertical = 4.dp)) {
                                        Text("Over \u00b7 resets tomorrow", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = t.fg)
                                    }
                                }
                                else -> Text(fmtHM(limit - g.usedSec) + " left", fontSize = 12.sp, color = c.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("\u203a", fontSize = 16.sp, color = c.onSurfaceVariant)
                        }
                        DashboardModel.usedFraction(g)?.let { f ->
                            Gap(12)
                            UsageBar(f, g.isOver, usageTrack(), graphicAccent(), c.error)
                        }
                    }
                }
            }
        }

        /* Streak */
        Gap(24)
        SectionTitle("Streak")
        Gap(12)
        val streakNow = DashboardModel.streakView(st)
        AppCard {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_flame), contentDescription = null,
                            tint = if (streakNow.current > 0) graphicWarn(dark) else c.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("${streakNow.current}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
                    }
                    Text("Best ${streakNow.best}", fontSize = 12.sp, color = c.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                val todayLabel = java.time.LocalDate.now().dayOfWeek
                    .getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DashboardModel.streakDays(st.streak.history, todayLabel, st.streak.brokenToday).forEach { DayDot(it) }
                }
            }
            if (st.streak.brokenToday && st.streak.reason.isNotBlank()) {
                Gap(8)
                Text(st.streak.reason, fontSize = 12.sp, color = c.onSurfaceVariant)
            }
            Gap(8)
            Text(
                when {
                    st.streak.brokenToday -> "Broken today. A new streak can start tomorrow."
                    streakNow.current == 0 -> "Stay within your daily limits to build it."
                    else -> "Kept ${plural(streakNow.current, "day")} in a row. Stay within your limits to keep it."
                },
                fontSize = 12.sp, color = c.onSurfaceVariant
            )
        }
        }

        Gap(24)
    }

    if (showFreeze) {
        FreezeDialog(st.streak, onDismiss = { showFreeze = false }, onConfirm = { mins -> Store.freeze(mins); showFreeze = false })
    }
}

/** The task ring. One segment per task, or one smooth arc when there are too many. See [DashboardModel.tasks]. */
@Composable
private fun TaskRing(t: DashboardModel.Tasks, counting: Color, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val doneColor = c.primary
    val description = "${t.done} of ${t.total} tasks done" + (if (t.counting.isNotEmpty()) ", ${t.counting.size} adding time" else "")
    // The arcs ease to their new share of the ring, so ticking a task visibly fills it up.
    val done by animateFloatAsState(t.done.toFloat(), tween(520, easing = FastOutSlowInEasing), label = "ringDone")
    val adding by animateFloatAsState(t.counting.size.toFloat(), tween(520, easing = FastOutSlowInEasing), label = "ringAdding")
    Box(modifier.clearAndSetSemantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 10.dp.toPx()
            val topLeft = Offset(sw / 2, sw / 2)
            val arc = Size(size.width - sw, size.height - sw)
            val n = t.segments.size
            when {
                n == 0 -> drawArc(c.outline, -90f, 360f, false, topLeft, arc, style = Stroke(sw))
                t.continuous -> {
                    drawArc(c.outline, -90f, 360f, false, topLeft, arc, style = Stroke(sw))
                    val doneSweep = 360f * done / t.total
                    val countSweep = 360f * adding / t.total
                    if (countSweep > 0f) drawArc(counting, -90f + doneSweep, countSweep, false, topLeft, arc, style = Stroke(sw))
                    if (doneSweep > 0f) drawArc(doneColor, -90f, doneSweep, false, topLeft, arc, style = Stroke(sw, cap = StrokeCap.Round))
                }
                else -> {
                    val gap = if (n == 1) 0f else 6f
                    val step = 360f / n
                    // Done, adding and later are contiguous zones. Splitting each slot where the eased
                    // boundaries cross it lets the colours flow into the next slot instead of snapping.
                    val zones = listOf(
                        Triple(0f, done, doneColor),
                        Triple(done, done + adding, counting),
                        Triple(done + adding, n.toFloat(), c.outline)
                    )
                    for (i in 0 until n) {
                        zones.forEach { (from, to, color) ->
                            val a = maxOf(from, i.toFloat())
                            val b = minOf(to, i + 1f)
                            if (b > a) {
                                drawArc(
                                    color,
                                    -90f + i * step + gap / 2f + (a - i) * (step - gap),
                                    (b - a) * (step - gap),
                                    false, topLeft, arc, style = Stroke(sw)
                                )
                            }
                        }
                    }
                }
            }
        }
        Text(if (t.total == 0) "\u2013" else "${t.done}/${t.total}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
    }
}

/**
 * The text beside the ring. A ticked task keeps its row while the tick plays, then slides away; the model's
 * counting list has already dropped it, so [shown] lags a moment behind.
 */
@Composable
private fun RingStatus(
    ring: DashboardModel.Tasks,
    colors: TaskColors,
    modifier: Modifier,
    onToggle: (Task) -> Unit
) {
    val c = MaterialTheme.colorScheme
    val style = LocalTickAnim.current
    var shown by remember { mutableStateOf(ring.counting) }
    var ticked by remember { mutableStateOf(emptySet<Long>()) }
    var leaving by remember { mutableStateOf(emptySet<Long>()) }

    LaunchedEffect(ring.counting) {
        val ids = ring.counting.map { it.id }.toSet()
        ticked = ticked - ids // an untick puts the task back before its row has left
        leaving = leaving - ids
        val gone = shown.filter { it.id !in ids }
        // Only a tick waits for its animation; a row that leaves for any other reason goes straight away.
        if (gone.none { it.id in ticked }) {
            shown = ring.counting
            return@LaunchedEffect
        }
        delay(tickHoldMs(style).toLong())
        leaving = leaving + gone.map { it.id }
        delay(300)
        shown = ring.counting
        leaving = emptySet()
        ticked = ticked - gone.map { it.id }.toSet()
    }

    Column(modifier) {
        when {
            ring.total == 0 && ring.optionalTotal == 0 ->
                Text("Add your first task", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
            shown.isNotEmpty() -> {
                Text("Adding time to your wait", fontSize = 12.sp, color = c.onSurfaceVariant)
                shown.take(3).forEach { t ->
                    key(t.id) {
                        AnimatedVisibility(
                            visible = t.id !in leaving,
                            exit = fadeOut(tween(180)) + shrinkVertically(tween(260))
                        ) {
                            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                CheckCircle(done = t.id in ticked, ring = colors.muted, label = t.name) {
                                    ticked = ticked + t.id
                                    onToggle(t)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(t.name, fontSize = 14.sp, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (ring.counting.size > 3) {
                    Text("+${ring.counting.size - 3} more", fontSize = 12.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            }
            ring.total > 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = c.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (ring.done == ring.total) "All done" else "All caught up",
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
            }
        }
        if (ring.optionalTotal > 0) {
            Text(
                "Optional ${ring.optionalDone}/${ring.optionalTotal}",
                fontSize = 12.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One streak dot: kept, missed, today on track (dashed), or today broken. */
@Composable
private fun DayDot(slot: DashboardModel.DaySlot) {
    val c = MaterialTheme.colorScheme
    val bad = tone("bad", isDarkColors()).fg
    val isToday = slot.state == DashboardModel.Day.TODAY_ON_TRACK || slot.state == DashboardModel.Day.TODAY_BROKEN
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            when (slot.state) {
                DashboardModel.Day.OK ->
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, contentDescription = "Kept", tint = c.surface, modifier = Modifier.size(14.dp))
                    }
                DashboardModel.Day.MISSED, DashboardModel.Day.TODAY_BROKEN ->
                    Box(Modifier.fillMaxSize().border(1.5.dp, bad, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = "Broken", tint = bad, modifier = Modifier.size(12.dp))
                    }
                DashboardModel.Day.TODAY_ON_TRACK ->
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(
                            c.primary, radius = size.minDimension / 2 - 1.dp.toPx(),
                            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
                        )
                    }
            }
        }
        Text(slot.label, fontSize = 12.sp, color = if (isToday) c.onSurface else c.onSurfaceVariant)
    }
}

@Composable
private fun UsageBlock(g: Group, showName: Boolean) {
    val c = MaterialTheme.colorScheme
    val limit = g.limitSec
    val over = limit != null && g.usedSec > limit
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (showName) g.name else "Today", fontWeight = FontWeight.SemiBold, color = c.onSurface)
            Text(
                if (limit == null) fmtUsed(g.usedSec) + " used, no limit"
                else fmtUsed(g.usedSec) + " of " + fmtHM(limit) + (if (over) " (over)" else ""),
                fontSize = 14.sp, color = c.onSurfaceVariant
            )
        }
        if (limit != null) {
            Gap(4)
            UsageBar(g.usedSec.toFloat() / limit.toFloat(), g.usedSec >= limit && over, usageTrack(), graphicAccent(), c.error)
        }
    }
}

/* =====================================================================
   Tasks
   ===================================================================== */

private const val TASKS_INFO =
    "Unfinished tasks add time to the wait. A task with a time adds it only after that time. Optional tasks add none."

@Composable
fun TasksScreen(st: AppState) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val tc = mainTaskColors()
    val c = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf<Task?>(null) }
    var adding by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Ticking a task re-ranks it. The ranking waits a moment so the tick animation plays first, then rows glide.
    val ranked = rememberPriorityOrdered(st.tasks)
    // At very large font sizes the Add button drops its word, so the title keeps its room.
    val compactAdd = LocalDensity.current.fontScale > 1.3f

    /** Removes a task and offers Undo. Only the latest removal can be undone: a newer one replaces the banner. */
    fun remove(t: Task) {
        val index = st.tasks.indexOfFirst { it.id == t.id }
        if (index < 0) return
        Store.removeTask(ctx, t.id)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = "Removed " + t.name,
                actionLabel = "Undo",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) Store.restoreTask(ctx, t, index)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Header: never scrolls. Title takes the free room; info and Add keep a 48dp target.
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) { ScreenTitle("Tasks") }
                InfoButton(TASKS_INFO)
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = { adding = true },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Add a task" }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    if (!compactAdd) {
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                }
            }

            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                listOf(Cat.IMPORTANT, Cat.ROUTINE, Cat.OPTIONAL).forEach { cat ->
                    Gap(24)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Text(cat.label, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground)
                        Spacer(Modifier.weight(1f))
                        Text(
                            when (cat) {
                                Cat.IMPORTANT -> "One-off. Deadline and start time optional."
                                Cat.ROUTINE -> "Repeats. Time optional."
                                Cat.OPTIONAL -> "One-off. Adds no wait."
                            },
                            fontSize = 12.sp, color = c.onSurfaceVariant, textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    Gap(8)
                    // A routine that doesn't come up today can't be ticked, so it sinks below the ones that do.
                    val list = ranked.filter { it.cat == cat }.sortedBy { !Schedule.listedToday(it, now) }
                    if (list.isEmpty()) {
                        Text("Nothing here yet. Tap Add to create one.", fontSize = 14.sp, color = c.onSurface)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            list.forEach { t ->
                                // Keyed by id: ticking re-ranks the list, and each row's tick animation and glide must stay with its task.
                                key(t.id) {
                                    val edit: (() -> Unit)? = if (cat != Cat.OPTIONAL) ({ editing = t }) else null
                                    Box(Modifier.glide()) {
                                        TaskRow(
                                            task = t, now = now, colors = tc,
                                            onToggle = { Store.toggleTask(ctx, t.id) },
                                            onEditDue = edit,
                                            onRemove = { remove(t) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Undo banner at the top, over the list. The screen already sits below the status bar, so
        // systemBarsPadding adds nothing today; it keeps the banner clear if this screen is ever moved.
        // SnackbarHost is a live region, so TalkBack reads the message when it appears.
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
        ) { data ->
            Snackbar(
                action = {
                    data.visuals.actionLabel?.let { label ->
                        TextButton(onClick = { data.performAction() }) { Text(label) }
                    }
                }
            ) {
                // A long task name is cut short so Undo always stays on screen.
                Text(data.visuals.message, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    editing?.let { t -> EditTaskDialog(t, onDismiss = { editing = null }) }
    if (adding) {
        AddTaskDialog(onDismiss = { adding = false }) { name, cat, plan ->
            Store.addTask(ctx, name, cat, plan.due, plan.remindMin, plan.startBy, plan.routineAt, plan.repeatMask)
            adding = false
        }
    }
}

/** Full-screen "New task" page. The form's own Add button submits; Close, Back and a tap outside all just close it. */
@Composable
private fun AddTaskDialog(onDismiss: () -> Unit, onAdd: (name: String, cat: Cat, plan: TaskPlan) -> Unit) {
    val c = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            modifier = Modifier.fillMaxSize().semantics { paneTitle = "New task" },
            color = c.background
        ) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "New task", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground,
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = c.onSurfaceVariant)
                    }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
                    AddTaskForm(listOf(Cat.ROUTINE, Cat.IMPORTANT, Cat.OPTIONAL), mainFormColors(), onAdd)
                }
            }
        }
    }
}

/* =====================================================================
   App groups
   ===================================================================== */

@Composable
fun AppsScreen(st: AppState) {
    val c = MaterialTheme.colorScheme
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Group?>(null) }
    var editPage by remember { mutableStateOf(0) }
    var deleting by remember { mutableStateOf<Group?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle(
            "App groups",
            "Each group has its own limit and rules. Time in any of its apps counts."
        )
        Gap(16)
        if (st.groups.isEmpty()) {
            AppCard {
                Text("No groups yet. Make one and pick the apps you want to slow down.", color = c.onSurface)
            }
        }
        st.groups.forEach { g ->
            GroupCard(g, st.streak, onEdit = { editPage = 0; editing = g }, onEditRules = { editPage = 1; editing = g }, onDelete = { deleting = g })
            Gap(8)
        }
        Gap(4)
        Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("New group") }
    }

    if (creating) GroupDialog(null, st, onDismiss = { creating = false })
    editing?.let { g -> GroupDialog(g, st, startPage = editPage, onDismiss = { editing = null }) }
    deleting?.let { g ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = c.surface,
            title = { Text("Delete " + g.name + "?") },
            text = { Text("Its apps will no longer be paused.", color = c.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = { Store.deleteGroup(g.id); deleting = null }) { Text("Delete", color = c.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GroupCard(g: Group, streak: Streak, onEdit: () -> Unit, onEditRules: () -> Unit, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    AppCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(c.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(g.name.take(1).uppercase(), color = c.onPrimary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
                    Text(plural(g.apps.size, "app"), fontSize = 14.sp, color = c.onSurfaceVariant)
                }
                TextButton(onClick = onEdit) { Text("Edit") }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Close, contentDescription = "Delete group " + g.name, tint = c.onSurfaceVariant)
                }
            }
            Gap(8)
            if (g.apps.isEmpty()) {
                Text("No apps yet. Tap Edit to add some.", fontSize = 14.sp, color = c.onSurfaceVariant)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    g.apps.forEach { pkg ->
                        val shape = RoundedCornerShape(50)
                        Row(
                            Modifier.clip(shape).border(1.5.dp, c.outline, shape).padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(pkg, 26.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(remember(pkg) { appLabel(ctx, pkg) }, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                        }
                    }
                }
            }
            Gap(12)
            // One short line of this group's rules. Tap it to change them.
            Text(
                groupRulesLine(g),
                fontSize = 14.sp, color = c.onSurfaceVariant,
                modifier = Modifier.clickable(onClickLabel = "Edit rules") { onEditRules() }
            )
            Gap(16)
            UsageBlock(g, showName = false)
            Gap(8)
            Rule()
            LimitEditor(g, streak)
        }
    }
}

private fun clampLimit(v: Int): Int = v.coerceIn(5, 720)

/** "Wait 5s + 5s per task · check every 10 min · blocked when time runs out". Short on purpose. */
private fun groupRulesLine(g: Group): String {
    val parts = mutableListOf("Wait ${fmtSec(g.baseSec)} + ${fmtSec(g.perTaskSec)} per task")
    parts += if (g.checkinMin > 0) "check every ${g.checkinMin} min" else "no time checks"
    if (g.strict) parts += "blocked when time runs out"
    when (g.sleep) {
        Sleep.Mode.BLOCK -> parts += "sleep: block"
        Sleep.Mode.DOUBLE -> parts += "sleep: x2"
        Sleep.Mode.OFF -> {}
    }
    return parts.joinToString(" \u00b7 ")
}

/** A limit change waiting for the user to confirm that it breaks their streak. [to] null means "turn it off". */
private class LimitChange(val to: Int?)

/**
 * The daily limit switch and steppers. Raising the limit or turning it off breaks the streak, so the first such
 * change of the day asks first. Lowering it, switching it on, and any change once today is already broken just apply.
 */
@Composable
private fun LimitEditor(g: Group, streak: Streak) {
    val limit = g.limitMin
    var pending by remember { mutableStateOf<LimitChange?>(null) }
    val request: (Int?) -> Unit = { to ->
        if (to != limit) {
            if (StreakRules.limitChangeBreaks(limit, to) && StreakRules.canStillBreak(streak)) pending = LimitChange(to)
            else Store.setLimit(g.id, to)
        }
    }
    SwitchRow(
        "Daily time limit",
        if (limit != null) "Limit: ${fmtHM(limit * 60L)} a day. Raising it or turning it off breaks your streak."
        else "No limit. Time is still counted.",
        limit != null
    ) { on -> request(if (on) 60 else null) }
    if (limit != null) {
        StepperRow("Hours", "", "${limit / 60} h",
            onMinus = { request(clampLimit(limit - 60)) },
            onPlus = { request(clampLimit(limit + 60)) })
        StepperRow("Minutes", "", "${limit % 60} min",
            onMinus = { request(clampLimit(limit - 5)) },
            onPlus = { request(clampLimit(limit + 5)) })
    }
    pending?.let { change ->
        val off = change.to == null
        StreakWarningDialog(
            title = if (off) "Turn off the daily limit?" else "Raise the daily limit?",
            what = if (off || limit == null) "${g.name} will have no daily limit."
            else "${g.name} would go from ${fmtHM(limit * 60L)} to ${fmtHM(change.to!! * 60L)} a day.",
            streak = streak,
            confirmLabel = if (off) "Turn off" else "Raise limit",
            onDismiss = { pending = null },
            onConfirm = { Store.setLimit(g.id, change.to); pending = null }
        )
    }
}

/** What the Rules page edits. It is only saved to the group when you tap Save. */
private data class RulesDraft(
    val baseSec: Int,
    val perTaskSec: Int,
    val checkinMin: Int,
    val strict: Boolean,
    /** The group's reminder line. Empty means none. Optional, unlike the four rules. */
    val reminder: String = "",
    /** What the group does during sleep hours. Off by default. */
    val sleep: Sleep.Mode = Sleep.Mode.OFF
)

/**
 * The numbers a NEW group's Rules page opens with. They are not a default that groups fall back on:
 * nothing is saved until you finish the Rules page and tap Save, and every group keeps its own copy.
 */
private val StartingRules = RulesDraft(baseSec = 5, perTaskSec = 5, checkinMin = 10, strict = false)

@Composable
private fun GroupDialog(group: Group?, st: AppState, startPage: Int = 0, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val creating = group == null
    var name by remember { mutableStateOf(group?.name ?: "") }
    var picked by remember { mutableStateOf(group?.apps ?: emptyList()) }
    var query by remember { mutableStateOf("") }
    // Page 0 picks the name and apps. Page 1 sets the rules, and every group must have them.
    var page by remember { mutableStateOf(startPage) }
    var rules by remember {
        mutableStateOf(group?.let { RulesDraft(it.baseSec, it.perTaskSec, it.checkinMin, it.strict, it.reminder, it.sleep) } ?: StartingRules)
    }
    val installed by produceState<List<InstalledApp>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { loadInstalledApps(ctx) }
    }
    val takenBy: Map<String, String> = remember(st.groups) {
        val m = HashMap<String, String>()
        st.groups.filter { it.id != group?.id }.forEach { other -> other.apps.forEach { m[it] = other.name } }
        m
    }
    val shown = (installed ?: emptyList<InstalledApp>()).filter { it.label.contains(query.trim(), ignoreCase = true) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.surface
        ) {
            Column(Modifier.padding(18.dp)) {
                Text(if (creating) "New app group" else "Edit group", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
                Gap(8)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Apps", page == 0, mainPillColors()) { page = 0 }
                    Pill("Rules", page == 1, mainPillColors()) { page = 1 }
                }
                Gap(12)

                if (page == 0) {
                    Text(
                        "An app can be in one group only.",
                        fontSize = 14.sp, color = c.onSurfaceVariant
                    )
                    Gap(12)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 24) name = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Group name") },
                        placeholder = { Text("For example, Social") }
                    )
                    Gap(8)
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Search your apps") }
                    )
                    Gap(8)
                    Box(Modifier.weight(1f)) {
                        if (installed == null) {
                            Text("Loading your apps\u2026", color = c.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        } else if (shown.isEmpty()) {
                            Text("No apps match.", color = c.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                        } else {
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(shown, key = { it.pkg }) { app ->
                                    val owner = takenBy[app.pkg]
                                    val locked = owner != null
                                    val on = app.pkg in picked
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .clickable(enabled = !locked) { picked = if (on) picked - app.pkg else picked + app.pkg }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppIcon(app.pkg, 36.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            app.label,
                                            modifier = Modifier.weight(1f),
                                            color = if (locked) c.onSurfaceVariant else c.onSurface,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (locked) Text("In $owner", fontSize = 14.sp, color = c.onSurfaceVariant)
                                        else CheckCircle(on, c.onSurfaceVariant, app.label) { picked = if (on) picked - app.pkg else picked + app.pkg }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        // The reminder comes first so it stays visible above the keyboard.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Reminder", fontWeight = FontWeight.SemiBold, color = c.onSurface)
                            InfoButton(
                                "A line you write yourself, a default one that says how long the app has been used without closing, or none. It shows for about 3 seconds before the wait at every time check. Tap it to skip."
                            )
                        }
                        Gap(4)
                        var rMode by remember { mutableIntStateOf(when (rules.reminder) { DEFAULT_REMINDER -> 0; "" -> 2; else -> 1 }) }
                        var customText by remember { mutableStateOf(if (rules.reminder == DEFAULT_REMINDER || rules.reminder.isEmpty()) "" else rules.reminder) }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill("Default", rMode == 0, mainPillColors()) { rMode = 0; rules = rules.copy(reminder = DEFAULT_REMINDER) }
                            Pill("Custom", rMode == 1, mainPillColors()) { rMode = 1; rules = rules.copy(reminder = customText) }
                            Pill("Off", rMode == 2, mainPillColors()) { rMode = 2; rules = rules.copy(reminder = "") }
                        }
                        Gap(4)
                        if (rMode == 1) {
                            OutlinedTextField(
                                value = customText,
                                onValueChange = { if (it.length <= MAX_REMINDER) { customText = it; rules = rules.copy(reminder = it) } },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 3,
                                placeholder = { Text("Is this how I want to spend my time?") },
                                supportingText = { Text("${customText.length}/$MAX_REMINDER") }
                            )
                        }
                        Gap(12)
                        Rule()
                        StepperRow("Base wait", "Seconds added to every wait in this group.", "${rules.baseSec}s",
                            onMinus = { rules = rules.copy(baseSec = (rules.baseSec - 5).coerceAtLeast(0)) },
                            onPlus = { rules = rules.copy(baseSec = (rules.baseSec + 5).coerceAtMost(120)) })
                        Rule()
                        StepperRow("Time per task", "Seconds added for each unfinished routine or important task.", "${rules.perTaskSec}s",
                            onMinus = { rules = rules.copy(perTaskSec = (rules.perTaskSec - 1).coerceAtLeast(1)) },
                            onPlus = { rules = rules.copy(perTaskSec = (rules.perTaskSec + 1).coerceAtMost(30)) })
                        Gap(8)
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceVariant).padding(12.dp)) {
                            val counted = st.countedTasks().size
                            Text(
                                "Right now: ${rules.baseSec}s + $counted \u00d7 ${rules.perTaskSec}s = ${rules.baseSec + counted * rules.perTaskSec}s.",
                                fontSize = 14.sp, color = c.onSurface
                            )
                        }
                        Rule()
                        StepperRow(
                            "Time check every",
                            "While you use an app in this group, the pause window comes back after this many minutes and you wait again. Off means never.",
                            if (rules.checkinMin == 0) "Off" else "${rules.checkinMin} min",
                            onMinus = { rules = rules.copy(checkinMin = (rules.checkinMin - 5).coerceAtLeast(0)) },
                            onPlus = { rules = rules.copy(checkinMin = (rules.checkinMin + 5).coerceAtMost(60)) }
                        )
                        Rule()
                        SwitchRow(
                            "Strict blocking",
                            "When this group runs out of time, block its apps until tomorrow. Freezing still works but resets your streak.",
                            rules.strict
                        ) { on -> rules = rules.copy(strict = on) }
                        Rule()
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Sleep mode", fontWeight = FontWeight.SemiBold, color = c.onSurface)
                            InfoButton(
                                "During your sleep hours (set in Settings). Block covers this group's apps with a calm sleep screen: getting past it takes a long wait and breaks your streak. Count double makes your time in this group run out twice as fast. Off does nothing."
                            )
                        }
                        Row(Modifier.padding(top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill("Off", rules.sleep == Sleep.Mode.OFF, mainPillColors()) { rules = rules.copy(sleep = Sleep.Mode.OFF) }
                            Pill("Block", rules.sleep == Sleep.Mode.BLOCK, mainPillColors()) { rules = rules.copy(sleep = Sleep.Mode.BLOCK) }
                            Pill("Count double", rules.sleep == Sleep.Mode.DOUBLE, mainPillColors()) { rules = rules.copy(sleep = Sleep.Mode.DOUBLE) }
                        }
                    }
                }

                // The name lives on the Apps page; say why Save is off instead of leaving it greyed out.
                if (page == 1 && name.trim().isEmpty()) {
                    Gap(8)
                    Text("Name your group on the Apps page to save it.", fontSize = 14.sp, color = c.error)
                }
                Gap(8)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    if (creating && page == 0) {
                        // A new group must pass through the Rules page before it can be saved.
                        Button(enabled = name.trim().isNotEmpty(), onClick = { page = 1 }) { Text("Next") }
                    } else {
                        Button(
                            enabled = name.trim().isNotEmpty(),
                            onClick = {
                                val n = name.trim()
                                if (group == null) {
                                    Store.addGroup(n, picked, rules.baseSec, rules.perTaskSec, rules.checkinMin, rules.strict, rules.reminder, rules.sleep)
                                } else {
                                    Store.updateGroup(group.id, n, picked, rules.baseSec, rules.perTaskSec, rules.checkinMin, rules.strict, rules.reminder, rules.sleep)
                                }
                                onDismiss()
                            }
                        ) { Text("Save") }
                    }
                }
            }
        }
    }
}

/* =====================================================================
   Settings
   ===================================================================== */

@Composable
fun SettingsScreen(st: AppState, perms: PermState, onPermissions: () -> Unit, onTour: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val s = st.settings
    var confirmClear by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLocked by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val dark = isDarkColors()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Settings", "Looks, permissions and privacy.")
        Gap(12)

        // Every section starts closed, so the whole screen reads as a short list. Tap a heading to open it.
        // Explanations hide behind the (i) beside a title instead of sitting under it.
        // The wait rules (base wait, time per task, time check, strict) live on each group, not here.
        CollapsibleSection("Look") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppCard {
                Column {
                    Text("Theme", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                    Gap(12)
                    Text("Accent color", fontSize = 14.sp, color = c.onSurfaceVariant)
                    Gap(8)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val shownPalettes = if (SHOW_DONATE_LINK || st.supporter) Palettes else Palettes.filter { !it.locked }
                        shownPalettes.forEach { p ->
                            val lockedNow = p.locked && !st.supporter
                            val sel = !lockedNow && s.palette == p.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    if (lockedNow) showLocked = true else Store.setSettings { it.copy(palette = p.id) }
                                }
                            ) {
                                Box(
                                    Modifier.size(42.dp).clip(CircleShape)
                                        .background(if (dark) p.dark else p.light)
                                        .border(3.dp, if (sel) c.onSurface else Color.Transparent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (lockedNow) Icon(Icons.Filled.Lock, contentDescription = "Supporter theme", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                Text(p.label, fontSize = 12.sp, color = if (sel) c.onSurface else c.onSurfaceVariant,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                            }
                        }
                    }
                    Gap(16)
                    Text("Appearance", fontSize = 14.sp, color = c.onSurfaceVariant)
                    Gap(8)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (id, label) ->
                            Pill(label, s.mode == id, mainPillColors()) { Store.setSettings { it.copy(mode = id) } }
                        }
                    }
                    Gap(16)
                    SubLabel(
                        "Font",
                        "Changes the text everywhere in Interlude, including the pause window. Home-screen widgets keep your phone's font."
                    )
                    Gap(4)
                    FontDropdown(s.font) { id -> Store.setSettings { it.copy(font = id) } }
                }
            }
            AppCard {
                Column {
                    Text("Animations", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                    Gap(12)
                    AnimationSettings(
                        tickAnim = s.tickAnim,
                        reminderAnim = s.reminderAnim,
                        onTick = { id -> Store.setSettings { it.copy(tickAnim = id) } },
                        onReminder = { id -> Store.setSettings { it.copy(reminderAnim = id) } }
                    )
                }
            }
          }
        }

        Gap(8)
        CollapsibleSection(
            "Sleep",
            info = "Set your sleep hours once. Then choose Block or Count double for each group on its Rules page. Phone, emergency calls and clock apps are never covered."
        ) {
            val ctx = LocalContext.current
            AppCard {
                Column {
                    Text(Sleep.summary(s.sleepPlan()), fontSize = 14.sp, color = c.onSurfaceVariant)
                    Gap(8)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Bedtime", fontWeight = FontWeight.SemiBold, color = c.onSurface, modifier = Modifier.weight(1f))
                        Pill(Sleep.timeText(s.bedMin), false, mainPillColors()) {
                            pickTimeOfDay(ctx, s.bedMin) { m -> Store.setSettings { it.copy(bedMin = m) } }
                        }
                    }
                    Rule()
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Wake time", fontWeight = FontWeight.SemiBold, color = c.onSurface, modifier = Modifier.weight(1f))
                        Pill(Sleep.timeText(s.wakeMin), false, mainPillColors()) {
                            pickTimeOfDay(ctx, s.wakeMin) { m -> Store.setSettings { it.copy(wakeMin = m) } }
                        }
                    }
                    Rule()
                    Column(Modifier.padding(vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Nights", fontWeight = FontWeight.SemiBold, color = c.onSurface)
                            InfoButton("A night is named for the day it starts. Friday night runs from Friday's bedtime to Saturday's wake time.")
                        }
                        Gap(8)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            java.time.DayOfWeek.values().forEach { d ->
                                val on = (s.sleepNights and Schedule.bit(d)) != 0
                                val label = d.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault())
                                Box(
                                    Modifier.size(36.dp).clip(CircleShape)
                                        .background(if (on) c.primary else Color.Transparent)
                                        .border(1.dp, if (on) c.primary else c.outline, CircleShape)
                                        .clickable {
                                            val next = s.sleepNights xor Schedule.bit(d)
                                            if (next != 0) Store.setSettings { it.copy(sleepNights = next) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) c.onPrimary else c.onSurface)
                                }
                            }
                        }
                    }
                    Rule()
                    StepperRow(
                        "Wait to open anyway",
                        "How long the sleep screen makes you wait before it opens an app. Opening anyway also breaks your streak.",
                        "${s.sleepWaitSec}s",
                        onMinus = { Store.setSettings { it.copy(sleepWaitSec = (it.sleepWaitSec - 10).coerceAtLeast(Sleep.MIN_WAIT_SEC)) } },
                        onPlus = { Store.setSettings { it.copy(sleepWaitSec = (it.sleepWaitSec + 10).coerceAtMost(Sleep.MAX_WAIT_SEC)) } }
                    )
                }
            }
        }

        Gap(8)
        CollapsibleSection("Keep Interlude running") {
            AppCard {
                SwitchRow(
                    "Status notification",
                    "Shows a small notification while Interlude is on. It helps some phones keep it running, and it comes back if you swipe it away. Turn this off to remove it. If Android turns Accessibility off, Interlude tells you.",
                    s.keepAlive
                ) { on ->
                    Store.setSettings { it.copy(keepAlive = on) }
                    GuardService.instance?.applyKeepAlive()
                }
            }
        }

        Gap(8)
        CollapsibleSection(
            "Permissions",
            info = "Accessibility and Display over other apps are required. The rest are optional but help."
        ) {
            AppCard {
                Column {
                    Text(
                        "${listOf(perms.accessibility, perms.overlay, perms.notifications, perms.exactAlarms, perms.battery).count { it }} of 5 turned on.",
                        fontSize = 14.sp, color = c.onSurfaceVariant
                    )
                    Gap(12)
                    OutlinedButton(onClick = onPermissions) { Text("Review permissions") }
                }
            }
        }

        Gap(8)
        CollapsibleSection("Help") {
            AppCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onTour) { Text("Take the tour") }
                    OutlinedButton(onClick = { showAbout = true }) { Text("About app") }
                }
            }
        }

        Gap(8)
        CollapsibleSection(
            "Privacy",
            info = "Everything stays on your phone. Interlude has no accounts or analytics and sends none of your data anywhere." +
                (if (st.consent) " Withdrawing consent stops Interlude from seeing which app is open, until you agree again." else "")
        ) {
            AppCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showPrivacy = true }) { Text("Privacy policy") }
                    if (st.consent) {
                        TextButton(onClick = { Store.setConsent(false); GuardService.instance?.applyKeepAlive() }) {
                            Text("Withdraw consent", color = c.error)
                        }
                    }
                }
            }
        }

        Gap(8)
        CollapsibleSection("Your rules today", info = "A summary of what Interlude will do today, group by group.") {
            AppCard {
                Column {
                    val rows = buildList {
                        st.groups.forEach { g ->
                            val limit = g.limitMin?.let { fmtHM(it * 60L) + " a day" } ?: "no limit"
                            add(g.name to "${fmtSec(st.rawWaitSec(g))} wait \u00b7 $limit" + (if (g.strict) " \u00b7 blocked when time runs out" else ""))
                        }
                        add("Streak" to "breaks if you go over, freeze, or raise or turn off a limit")
                    }
                    rows.forEachIndexed { i, (k, v) ->
                        if (i > 0) Rule()
                        RuleRow(k, v)
                    }
                }
            }
        }

        Gap(24)
        OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Clear everything", color = c.error)
        }
        Gap(16)
    }

    if (showPrivacy) PrivacyDialog(onDismiss = { showPrivacy = false })
    if (showAbout) AboutDialog(onDismiss = { showAbout = false })

    if (showLocked) {
        AlertDialog(
            onDismissRequest = { showLocked = false },
            containerColor = c.surface,
            title = { Text("Supporter theme") },
            text = {
                Text(
                    "Olive and Sand are for supporters. See Support Interlude in Settings.",
                    color = c.onSurfaceVariant
                )
            },
            confirmButton = { TextButton(onClick = { showLocked = false }) { Text("OK") } }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = c.surface,
            title = { Text("Clear everything?") },
            text = { Text("This removes your tasks, groups, streak and settings.", color = c.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = { Store.clearAll(ctx); GuardService.instance?.applyKeepAlive(); confirmClear = false }) { Text("Clear", color = c.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun RuleRow(label: String, value: String) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Text(label, fontSize = 14.sp, color = c.onSurface)
        Text(
            value,
            fontSize = 14.sp, color = c.onSurfaceVariant, textAlign = TextAlign.End,
            modifier = Modifier.weight(1f).padding(start = 16.dp)
        )
    }
}
