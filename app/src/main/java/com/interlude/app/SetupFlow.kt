package com.interlude.app

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The guided first-run setup, shown once to a new user: welcome, permissions, a first group (apps, then how firm, with a
 * reminder), tasks, and the look. Everything can be skipped: "Skip setup" leaves from any page, and the Dashboard keeps
 * reminding about missing permissions. The group is created when "Next" is tapped on the rules page; going back and
 * tapping it again replaces the groups this setup made. What to suggest and the presets come from [Onboarding] (tested).
 * This file only draws.
 */
private const val PAGES = 6

@Composable
fun SetupFlow(perms: PermState, onRefresh: () -> Unit, onFinished: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var page by rememberSaveable { mutableIntStateOf(0) }
    // The first group's choices live here so they survive moving between pages. Apps are kept as one text (a list isn't saveable).
    var groupsEncoded by rememberSaveable { mutableStateOf("") }
    var presetId by rememberSaveable { mutableStateOf("") }
    var reminder by rememberSaveable { mutableStateOf("") }
    // Ids of the groups created by this setup, so going back and tapping Next again replaces them instead of adding duplicates.
    var createdGroups by rememberSaveable { mutableStateOf("") }
    // System Back steps back through the pages, like the arrow does.
    androidx.activity.compose.BackHandler(enabled = page > 0) { page-- }
    val apps = groupsEncoded.split(";").flatMap { it.substringAfter("|", "").split(",") }.filter { it.isNotBlank() }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) {
                IconButton(onClick = { page-- }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.onSurfaceVariant)
                }
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(PAGES) { i ->
                    Box(
                        Modifier.height(6.dp).width(if (i == page) 16.dp else 6.dp).clip(RoundedCornerShape(3.dp))
                            .background(if (i == page) c.primary else c.outline)
                    )
                }
            }
            TextButton(onClick = onFinished) { Text("Skip setup", color = c.onSurfaceVariant) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (page) {
                0 -> WelcomePage(onNext = { page = 1 })
                1 -> PermissionsScreen(perms, onRefresh = onRefresh, onDone = { page = 2 })
                2 -> PickGroupPage(
                    apps = apps,
                    selectedEncoded = groupsEncoded,
                    onChoose = { enc -> groupsEncoded = enc },
                    onSkip = { page = 5 },
                    onNext = { page = 3 }
                )
                3 -> FirmnessPage(
                    groupsEncoded = groupsEncoded, presetId = presetId, reminder = reminder,
                    onPreset = { presetId = it },
                    onReminder = { reminder = it },
                    onSkip = { page = 5 },
                    onNext = {
                        createdGroups.split(",").mapNotNull { it.toLongOrNull() }.forEach { Store.deleteGroup(it) }
                        val p = Onboarding.presets.first { it.id == presetId }
                        createdGroups = groupsEncoded.split(";").filter { it.isNotBlank() }.mapNotNull { entry ->
                            val name = entry.substringBefore("|").trim().ifBlank { "My apps" }
                            val pkgs = entry.substringAfter("|", "").split(",").filter { it.isNotBlank() }
                            if (pkgs.isNotEmpty()) Store.addGroup(name, pkgs, p.baseSec, p.perTaskSec, p.checkinMin, p.strict, reminder).toString() else null
                        }.joinToString(",")
                        page = 4
                    }
                )
                4 -> TasksSetupPage(onNext = { page = 5 }, onSkip = { page = 5 })
                else -> LookPage(onFinish = onFinished)
            }
        }
    }
}

@Composable
private fun WelcomePage(onNext: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val amber = c.secondary
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        // A small taste of the Dashboard ring: done, done, adding time, later, later.
        Canvas(Modifier.size(120.dp)) {
            val sw = 10.dp.toPx()
            val topLeft = Offset(sw / 2, sw / 2)
            val arc = Size(size.width - sw, size.height - sw)
            val colors = listOf(c.primary, c.primary, amber, c.outline, c.outline)
            colors.forEachIndexed { i, col ->
                drawArc(col, -90f + i * 72f + 3f, 66f, false, topLeft, arc, style = Stroke(sw))
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Interlude", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.onBackground)
        Spacer(Modifier.height(8.dp))
        Text(
            "A short pause before the apps that take your time.",
            fontSize = 14.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.weight(1f))
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("Get started") }
    }
}

@Composable
private fun PickGroupPage(
    apps: List<String>,
    selectedEncoded: String,
    onChoose: (String) -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val installed by produceState<List<InstalledApp>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { loadInstalledApps(ctx) }
    }
    val suggestions = remember(installed) {
        installed?.let { list ->
            Onboarding.suggestions(list.map { Onboarding.AppLite(it.pkg, it.label, it.kind) }, ctx.packageName)
        } ?: emptyList()
    }
    var picking by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<String?>(null) }
    var selectedSugs by rememberSaveable { mutableStateOf(selectedEncoded.split(";").map { it.substringBefore("|").trim() }.filter { it.isNotBlank() }.joinToString(",")) }
    val selectedSet = remember(selectedSugs) { selectedSugs.split(",").filter { it.isNotBlank() }.toSet() }
    val edited = remember { mutableStateMapOf<String, List<String>>() }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("Pick your first group", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground)
            Text("Found on your phone. You can change the apps.", fontSize = 14.sp, color = c.onSurfaceVariant)
            Gap(16)
            if (installed == null) {
                Text("Looking at your apps\u2026", fontSize = 14.sp, color = c.onSurfaceVariant)
            }
            suggestions.forEach { s ->
                val selected = s.name in selectedSet
                val pkgs = edited[s.name] ?: s.apps.map { it.pkg }
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(shape)
                        .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outline, shape)
                        .background(c.surface)
                        .clickable {
                            val next = if (selected) selectedSet - s.name else selectedSet + s.name
                            selectedSugs = next.joinToString(",")
                            val chosen = suggestions.filter { it.name in next }
                            val enc = chosen.joinToString(";") { g -> g.name + "|" + (edited[g.name] ?: g.apps.map { it.pkg }).joinToString(",") }
                            if (enc.isNotBlank()) onChoose(enc)
                        }
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                        Spacer(Modifier.weight(1f))
                        Text(plural(pkgs.size, "app"), fontSize = 12.sp, color = c.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { picking = true; editingGroup = s.name }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("Change apps", fontSize = 12.sp) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        s.apps.take(6).forEach { AppIcon(it.pkg, 28.dp) }
                        if (s.apps.size > 6) Text("+${s.apps.size - 6}", fontSize = 12.sp, color = c.onSurfaceVariant)
                    }
                }
            }
            if (installed != null && suggestions.isEmpty()) {
                Text("No obvious groups found. Choose the apps yourself.", fontSize = 14.sp, color = c.onSurfaceVariant)
            }
            TextButton(onClick = { picking = true }) { Text(if (apps.isEmpty()) "Choose apps myself" else "Change apps") }
            if (apps.isNotEmpty()) {
                Text(plural(apps.size, "app") + " selected", fontSize = 12.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            Gap(8)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f)) { Text("Skip") }
            Button(onClick = onNext, enabled = apps.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Next") }
        }
    }

    if (picking) {
        SetupAppPicker(
            installed = installed ?: emptyList(),
            initial = (editingGroup?.let { edited[it] } ?: apps).toSet(),
            onDone = { chosen ->
                picking = false
                val g = editingGroup
                if (g != null) {
                    if (chosen.isNotEmpty()) edited[g] = chosen
                    editingGroup = null
                } else if (chosen.isNotEmpty()) {
                    onChoose("My apps|" + chosen.joinToString(","))
                }
            },
            onCancel = { picking = false }
        )
    }
}

/** A plain list of every app with a tick, for "Choose apps myself". */
@Composable
private fun SetupAppPicker(installed: List<InstalledApp>, initial: Set<String>, onDone: (List<String>) -> Unit, onCancel: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var picked by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    val shown = installed.filter { it.label.contains(query.trim(), ignoreCase = true) }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f).padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = c.surface
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("Choose apps", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onSurface)
                Gap(8)
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text("Search your apps") }
                )
                Gap(8)
                LazyColumn(Modifier.weight(1f)) {
                    items(shown, key = { it.pkg }) { app ->
                        val on = app.pkg in picked
                        Row(
                            Modifier.fillMaxWidth().clickable { picked = if (on) picked - app.pkg else picked + app.pkg }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIcon(app.pkg, 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, modifier = Modifier.weight(1f), color = c.onSurface, fontWeight = FontWeight.Medium)
                            CheckCircle(on, c.onSurfaceVariant, app.label) { picked = if (on) picked - app.pkg else picked + app.pkg }
                        }
                    }
                }
                Gap(8)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onDone(installed.filter { it.pkg in picked }.map { it.pkg }) }) { Text("Done") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FirmnessPage(
    groupsEncoded: String,
    presetId: String,
    reminder: String,
    onPreset: (String) -> Unit,
    onReminder: (String) -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("How firm do you want with your apps?", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground)
            Text("You can fine-tune this later on the group's Rules page.", fontSize = 14.sp, color = c.onSurfaceVariant)
            Gap(16)
            Onboarding.presets.forEach { p ->
                val selected = presetId == p.id
                val shape = RoundedCornerShape(16.dp)
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(shape)
                        .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outline, shape)
                        .background(c.surface)
                        .clickable { onPreset(p.id) }
                        .padding(14.dp)
                ) {
                    Text(p.label, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                    Text(p.line, fontSize = 14.sp, color = c.onSurfaceVariant)
                }
            }
            Gap(8)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Reminder", fontWeight = FontWeight.SemiBold, color = c.onSurface)
                InfoButton("A line you write yourself, a default one that says how long the app has been used without closing, or none. It shows for about 3 seconds before the wait at every time check. Tap it to skip.")
            }
            Gap(4)
            var rMode by rememberSaveable { mutableIntStateOf(when (reminder) { DEFAULT_REMINDER -> 0; "" -> 2; else -> 1 }) }
            var customText by rememberSaveable { mutableStateOf(if (reminder == DEFAULT_REMINDER || reminder.isEmpty()) "" else reminder) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("Default", rMode == 0, mainPillColors()) { rMode = 0; onReminder(DEFAULT_REMINDER) }
                Pill("Custom", rMode == 1, mainPillColors()) { rMode = 1; if (customText.isNotEmpty()) onReminder(customText) }
                Pill("Off", rMode == 2, mainPillColors()) { rMode = 2; onReminder("") }
            }
            Gap(4)
            if (rMode == 1) {
                OutlinedTextField(
                    value = customText,
                    onValueChange = { if (it.length <= MAX_REMINDER) { customText = it; onReminder(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 3,
                    placeholder = { Text("Is this how I want to spend my time?") },
                    supportingText = { Text("${customText.length}/$MAX_REMINDER") }
                )
            }
            Gap(8)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f)) { Text("Skip") }
            // Picking how firm is required to create the group: there is no default.
            Button(onClick = onNext, enabled = presetId.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Next") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookPage(onFinish: () -> Unit) {
    val st by Store.state.collectAsState()
    val s = st.settings
    val c = MaterialTheme.colorScheme
    val dark = isDarkColors()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("Make it yours", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground)
            Text("You can change these any time in Settings.", fontSize = 14.sp, color = c.onSurfaceVariant)
            Gap(16)
            AppCard {
                Column {
                    Text("Accent color", fontSize = 14.sp, color = c.onSurfaceVariant)
                    Gap(8)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Palettes.filter { !it.locked || st.supporter }.forEach { p ->
                            val sel = s.palette == p.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable { Store.setSettings { it.copy(palette = p.id) } }
                            ) {
                                Box(
                                    Modifier.size(42.dp).clip(CircleShape).background(if (dark) p.dark else p.light)
                                        .border(3.dp, if (sel) c.onSurface else Color.Transparent, CircleShape)
                                )
                                Text(
                                    p.label, fontSize = 12.sp, color = if (sel) c.onSurface else c.onSurfaceVariant,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                                )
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
                    Text("Font", fontSize = 14.sp, color = c.onSurfaceVariant)
                    Gap(8)
                    FontDropdown(s.font) { id -> Store.setSettings { it.copy(font = id) } }
                }
            }
            Gap(8)
        }
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) { Text("Finish") }
    }
}

@Composable
private fun TasksSetupPage(onNext: () -> Unit, onSkip: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val st by Store.state.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("Add a couple of tasks", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground)
            Text("Routines repeat; important tasks add time to the wait.", fontSize = 14.sp, color = c.onSurfaceVariant)
            Gap(16)
            AppCard {
                AddTaskForm(listOf(Cat.ROUTINE, Cat.IMPORTANT, Cat.OPTIONAL), mainFormColors()) { name, cat, plan ->
                    Store.addTask(ctx, name, cat, plan.due, plan.remindMin, plan.startBy, plan.routineAt, plan.repeatMask)
                }
            }
            if (st.tasks.isNotEmpty()) {
                Gap(12)
                AppCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        st.tasks.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(if (t.cat == Cat.IMPORTANT) c.primary else c.onSurfaceVariant))
                                Spacer(Modifier.width(8.dp))
                                Text(t.cat.label + ": " + t.name, fontSize = 14.sp, color = c.onSurface, modifier = Modifier.weight(1f))
                                IconButton(onClick = { Store.removeTask(ctx, t.id) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove " + t.name, tint = c.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f)) { Text("Skip") }
            Button(onClick = onNext, modifier = Modifier.weight(1f)) { Text("Next") }
        }
    }
}
