@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.interlude.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import kotlinx.coroutines.withContext

@Composable
internal fun Gap(h: Int) {
    Spacer(Modifier.height(h.dp))
}

@Composable
private fun Rule() {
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

@Composable
fun DashboardScreen(st: AppState, needsSetup: Boolean, onSetup: () -> Unit) {
    val now = rememberNow()
    var showFreeze by remember { mutableStateOf(false) }
    val frozen = st.freezeUntil > now
    val c = MaterialTheme.colorScheme
    val dark = isDarkColors()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Dashboard", "Your streak and today at a glance.")
        if (!needsSetup || st.supporter) {
            Gap(12)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!needsSetup) StatusPill("Guard on", "ok")
                if (st.supporter) SupporterBadge()
            }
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

        Gap(24)
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("${st.streak.current}", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
                    Text("day streak", fontSize = 14.sp, color = c.onSurfaceVariant)
                }
                Spacer(Modifier.width(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        frozen -> StatusPill("Frozen", "neutral")
                        st.streak.brokenToday -> StatusPill("Streak broken today", "bad")
                        else -> StatusPill("On track today", "ok")
                    }
                    Text(
                        if (st.streak.brokenToday) st.streak.reason + ". It starts again tomorrow."
                        else "A day counts at midnight if you stay within your limits.",
                        fontSize = 14.sp, color = c.onSurfaceVariant
                    )
                    Text("Best: " + plural(st.streak.best, "day"), fontSize = 14.sp, color = c.onSurfaceVariant)
                }
            }
        }

        if (frozen) {
            Gap(12)
            val bg = c.surfaceVariant
            val fg = c.onSurface
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Frozen", fontWeight = FontWeight.SemiBold, color = fg)
                    Text(fmtDuration(st.freezeUntil - now) + " left. Apps open with no pause.", fontSize = 14.sp, color = fg)
                }
                TextButton(onClick = { Store.unfreeze() }) { Text("Unfreeze", color = fg) }
            }
        }

        Gap(12)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val doneN = st.tasks.count { it.done }
            listOf(
                "Interruptions" to st.pauses.toString(),
                "Closed instead" to st.closed.toString(),
                "Tasks done" to "$doneN/${st.tasks.size}"
            ).forEach { (label, value) ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(c.surface)
                        .border(1.dp, c.outline, RoundedCornerShape(14.dp)).padding(12.dp)
                ) {
                    Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
                    Text(label, fontSize = 14.sp, color = c.onSurfaceVariant)
                }
            }
        }

        Gap(24)
        SectionTitle("Usage today")
        Gap(8)
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (st.groups.isEmpty()) {
                    Text("No groups yet. Add one in the Apps tab.", color = c.onSurfaceVariant, fontSize = 14.sp)
                }
                st.groups.forEach { g -> UsageBlock(g, showName = true) }
            }
        }

        Gap(24)
        SectionTitle("Last 7 days")
        Gap(8)
        AppCard {
            val hist = st.streak.history.takeLast(7)
            val slots: List<DayRec?> = List<DayRec?>(7 - hist.size) { null } + hist
            Row(Modifier.fillMaxWidth()) {
                slots.forEach { h ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        val ok = h?.ok == true
                        val bg = when {
                            h == null -> Color.Transparent
                            ok -> c.primary
                            else -> tone("bad", dark).bg
                        }
                        val fg = when {
                            ok -> c.onPrimary
                            else -> tone("bad", dark).fg
                        }
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(bg)
                                .border(if (h == null) 1.5.dp else 0.dp, if (h == null) c.outline else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (h != null) Text(if (ok) "\u2713" else "\u00d7", fontWeight = FontWeight.Bold, color = fg)
                        }
                        Text(h?.label ?: "\u2013", fontSize = 12.sp, color = c.onSurfaceVariant)
                    }
                }
            }
        }

        if (!frozen) {
            Gap(24)
            AppCard {
                Column {
                    Text("Freeze interruptions", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
                    Gap(4)
                    Text(
                        "Need an app right now? Guarded apps open with no pause for a while. Your streak resets to 0.",
                        fontSize = 14.sp, color = c.onSurfaceVariant
                    )
                    Gap(12)
                    OutlinedButton(onClick = { showFreeze = true }) { Text("Freeze") }
                }
            }
        }
    }

    if (showFreeze) {
        FreezeDialog(onDismiss = { showFreeze = false }, onConfirm = { mins -> Store.freeze(mins); showFreeze = false })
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
            UsageBar(g.usedSec.toFloat() / limit.toFloat(), g.usedSec >= limit && over, c.surfaceVariant, c.primary, c.error)
        }
    }
}

/* =====================================================================
   Tasks
   ===================================================================== */

@Composable
fun TasksScreen(st: AppState) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val tc = mainTaskColors()
    val c = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf<Task?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle(
            "Tasks",
            "Each unfinished routine or important task adds time to the wait. Optional tasks add none. Routine tasks can only be added here."
        )
        listOf(Cat.IMPORTANT, Cat.ROUTINE, Cat.OPTIONAL).forEach { cat ->
            Gap(24)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text(cat.label, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground)
                Spacer(Modifier.weight(1f))
                Text(
                    when (cat) {
                        Cat.IMPORTANT -> "One-off. Deadline optional."
                        Cat.ROUTINE -> "Repeats every day."
                        Cat.OPTIONAL -> "One-off. Adds no wait."
                    },
                    fontSize = 12.sp, color = c.onSurfaceVariant, textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.4f)
                )
            }
            Gap(8)
            val list = st.tasks.filter { it.cat == cat }.sortedWith(compareBy<Task>({ it.due ?: Long.MAX_VALUE }, { it.id }))
            if (list.isEmpty()) {
                Text("Nothing here yet.", fontSize = 14.sp, color = c.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    list.forEach { t ->
                        val edit: (() -> Unit)? = if (cat == Cat.IMPORTANT) ({ editing = t }) else null
                        TaskRow(
                            task = t, now = now, colors = tc,
                            onToggle = { Store.toggleTask(ctx, t.id) },
                            onEditDue = edit,
                            onRemove = { Store.removeTask(ctx, t.id) }
                        )
                    }
                }
            }
        }

        Gap(24)
        AppCard {
            Column {
                Text("Add a task", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
                Gap(8)
                AddTaskForm(listOf(Cat.ROUTINE, Cat.IMPORTANT, Cat.OPTIONAL), mainFormColors()) { name, cat, due, remind ->
                    Store.addTask(ctx, name, cat, due, remind)
                }
            }
        }
    }

    editing?.let { t -> EditDueDialog(t, onDismiss = { editing = null }) }
}

/* =====================================================================
   App groups
   ===================================================================== */

@Composable
fun AppsScreen(st: AppState) {
    val c = MaterialTheme.colorScheme
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Group?>(null) }
    var deleting by remember { mutableStateOf<Group?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle(
            "App groups",
            "Each group shares one daily time limit. Time in any of its apps counts."
        )
        Gap(16)
        if (st.groups.isEmpty()) {
            AppCard {
                Text("No groups yet. Make one and pick the apps you want to slow down.", color = c.onSurfaceVariant)
            }
        }
        st.groups.forEach { g ->
            GroupCard(g, onEdit = { editing = g }, onDelete = { deleting = g })
            Gap(8)
        }
        Gap(4)
        Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("New group") }
    }

    if (creating) GroupDialog(null, st, onDismiss = { creating = false })
    editing?.let { g -> GroupDialog(g, st, onDismiss = { editing = null }) }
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
private fun GroupCard(g: Group, onEdit: () -> Unit, onDelete: () -> Unit) {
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
            Gap(16)
            UsageBlock(g, showName = false)
            Gap(8)
            Rule()
            LimitEditor(g)
        }
    }
}

private fun clampLimit(v: Int): Int = v.coerceIn(5, 720)

@Composable
private fun LimitEditor(g: Group) {
    val limit = g.limitMin
    SwitchRow(
        "Daily time limit",
        if (limit != null) "Limit: ${fmtHM(limit * 60L)} a day." else "No limit. Time is still counted.",
        limit != null
    ) { on -> Store.setLimit(g.id, if (on) 60 else null) }
    if (limit != null) {
        StepperRow("Hours", "", "${limit / 60} h",
            onMinus = { Store.setLimit(g.id, clampLimit(limit - 60)) },
            onPlus = { Store.setLimit(g.id, clampLimit(limit + 60)) })
        StepperRow("Minutes", "", "${limit % 60} min",
            onMinus = { Store.setLimit(g.id, clampLimit(limit - 5)) },
            onPlus = { Store.setLimit(g.id, clampLimit(limit + 5)) })
    }
}

@Composable
private fun GroupDialog(group: Group?, st: AppState, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(group?.name ?: "") }
    var picked by remember { mutableStateOf(group?.apps ?: emptyList()) }
    var query by remember { mutableStateOf("") }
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
                Text(if (group == null) "New app group" else "Edit group", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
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
                                    else CheckCircle(on, c.onSurfaceVariant) { picked = if (on) picked - app.pkg else picked + app.pkg }
                                }
                            }
                        }
                    }
                }
                Gap(8)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        enabled = name.trim().isNotEmpty(),
                        onClick = {
                            val n = name.trim()
                            if (group == null) Store.addGroup(n, picked) else Store.updateGroup(group.id, n, picked)
                            onDismiss()
                        }
                    ) { Text("Save") }
                }
            }
        }
    }
}

/* =====================================================================
   Settings
   ===================================================================== */

@Composable
fun SettingsScreen(st: AppState, perms: PermState, onPermissions: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val s = st.settings
    var confirmClear by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLocked by remember { mutableStateOf(false) }
    val dark = isDarkColors()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Settings", "Wait times, limits and looks.")
        Gap(24)
        AppCard {
            Column {
                StepperRow("Base wait", "Added to every wait.", "${s.baseSec}s",
                    onMinus = { Store.setSettings { it.copy(baseSec = (it.baseSec - 5).coerceAtLeast(0)) } },
                    onPlus = { Store.setSettings { it.copy(baseSec = (it.baseSec + 5).coerceAtMost(120)) } })
                Rule()
                StepperRow("Time per task", "Added for each unfinished routine or important task.", "${s.perTaskSec}s",
                    onMinus = { Store.setSettings { it.copy(perTaskSec = (it.perTaskSec - 1).coerceAtLeast(1)) } },
                    onPlus = { Store.setSettings { it.copy(perTaskSec = (it.perTaskSec + 1).coerceAtMost(30)) } })
                Gap(8)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surfaceVariant).padding(12.dp)) {
                    Text(
                        "Right now: ${s.baseSec}s + ${st.countedTasks().size} \u00d7 ${s.perTaskSec}s = ${st.rawWaitSec()}s.",
                        fontSize = 14.sp, color = c.onSurface
                    )
                }
            }
        }

        Gap(24)
        SectionTitle("Limits")
        Gap(8)
        AppCard {
            Column {
                SwitchRow(
                    "Strict blocking",
                    "When a group runs out of time, block its apps until tomorrow. Freezing still works but resets your streak.",
                    s.strict
                ) { on -> Store.setSettings { it.copy(strict = on) } }
                Rule()
                StepperRow(
                    "Time check every",
                    "While you use a guarded app, the pause window comes back after this many minutes and you wait again. Off means never.",
                    if (s.checkinMin == 0) "Off" else "${s.checkinMin} min",
                    onMinus = { Store.setSettings { it.copy(checkinMin = (it.checkinMin - 5).coerceAtLeast(0)) } },
                    onPlus = { Store.setSettings { it.copy(checkinMin = (it.checkinMin + 5).coerceAtMost(60)) } }
                )
            }
        }

        Gap(24)
        SectionTitle("Color theme")
        Gap(8)
        AppCard {
            Column {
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
            }
        }

        Gap(24)
        SectionTitle("Font")
        Gap(8)
        AppCard {
            Column {
                Text(
                    "Changes the text everywhere in Interlude, including the pause window. Home-screen widgets keep your phone's font.",
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
                Gap(12)
                val currentFont = fontOf(s.font).id
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FontChoices.forEach { f ->
                        val sel = currentFont == f.id
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            Modifier.fillMaxWidth().clip(shape)
                                .border(if (sel) 2.dp else 1.dp, if (sel) c.primary else c.outline, shape)
                                .clickable { Store.setSettings { it.copy(font = f.id) } }
                                .padding(if (sel) 11.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(f.label, fontFamily = f.family, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                                Text(f.vibe, fontFamily = f.family, fontSize = 14.sp, color = c.onSurfaceVariant)
                                Gap(4)
                                Text(FONT_SAMPLE, fontFamily = f.family, fontSize = 16.sp, color = c.onSurface)
                            }
                            Box(
                                Modifier.size(20.dp).clip(CircleShape)
                                    .background(if (sel) c.primary else Color.Transparent)
                                    .border(2.dp, if (sel) c.primary else c.outline, CircleShape)
                            )
                        }
                    }
                }
            }
        }

        Gap(24)
        SectionTitle("Keep Interlude running")
        Gap(8)
        AppCard {
            Column {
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

        Gap(24)
        SectionTitle("Permissions")
        Gap(8)
        AppCard {
            Column {
                Text(
                    "${listOf(perms.accessibility, perms.overlay, perms.notifications, perms.exactAlarms, perms.battery).count { it }} of 5 turned on. Accessibility and Display over other apps are required. The rest are optional but help.",
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
                Gap(12)
                OutlinedButton(onClick = onPermissions) { Text("Review permissions") }
            }
        }

        Gap(24)
        if (SHOW_DONATE_LINK || st.supporter) {
            SupportCard(st)
            Gap(24)
        }
        SectionTitle("Privacy")
        Gap(8)
        AppCard {
            Column {
                Text(
                    "Everything stays on your phone. Interlude has no internet permission.",
                    fontSize = 14.sp, color = c.onSurfaceVariant
                )
                Gap(12)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showPrivacy = true }) { Text("Privacy policy") }
                    if (st.consent) {
                        TextButton(onClick = { Store.setConsent(false) }) {
                            Text("Withdraw consent", color = c.error)
                        }
                    }
                }
                if (st.consent) {
                    Gap(4)
                    Text(
                        "Withdrawing stops Interlude from seeing which app is open, until you agree again.",
                        fontSize = 14.sp, color = c.onSurfaceVariant
                    )
                }
            }
        }

        Gap(24)
        SectionTitle("Your rules today")
        Gap(8)
        AppCard {
            Column {
                val rows = buildList {
                    add("Wait before opening" to "${st.rawWaitSec()}s")
                    add("Time check" to (if (s.checkinMin > 0) "every ${s.checkinMin} min" else "off"))
                    st.groups.forEach { g -> add(g.name to (g.limitMin?.let { fmtHM(it * 60L) + " a day" } ?: "no limit")) }
                    add("Over the limit" to (if (s.strict) "blocked until tomorrow" else "streak resets, wait doubles"))
                    add("Freeze" to "streak resets")
                }
                rows.forEachIndexed { i, (k, v) ->
                    if (i > 0) Rule()
                    RuleRow(k, v)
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
                TextButton(onClick = { Store.clearAll(ctx); confirmClear = false }) { Text("Clear", color = c.error) }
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
