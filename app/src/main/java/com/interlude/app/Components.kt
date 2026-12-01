@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.interlude.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.format.DateFormat
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/* ---------- Small helpers ---------- */

/** Current time, refreshed every 20 seconds so deadlines stay accurate on screen. */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            now = System.currentTimeMillis()
        }
    }
    return now
}

data class InstalledApp(val pkg: String, val label: String, val kind: Onboarding.Kind = Onboarding.Kind.OTHER)

/** The app's own category (Android 8+), used to suggest groups in the first-run setup. */
private fun kindOf(category: Int): Onboarding.Kind = when (category) {
    android.content.pm.ApplicationInfo.CATEGORY_GAME -> Onboarding.Kind.GAME
    android.content.pm.ApplicationInfo.CATEGORY_SOCIAL -> Onboarding.Kind.SOCIAL
    android.content.pm.ApplicationInfo.CATEGORY_VIDEO -> Onboarding.Kind.VIDEO
    else -> Onboarding.Kind.OTHER
}

fun loadInstalledApps(ctx: Context): List<InstalledApp> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(pm).toString(), kindOf(it.activityInfo.applicationInfo.category)) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

fun appLabel(ctx: Context, pkg: String): String = try {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (e: Exception) {
    pkg
}

@Composable
fun AppIcon(pkg: String, size: Dp = 36.dp) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) {
        try {
            val d = ctx.packageManager.getApplicationIcon(pkg)
            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            d.setBounds(0, 0, 96, 96)
            d.draw(c)
            b.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    val shape = RoundedCornerShape(10.dp)
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(size).clip(shape))
    } else {
        Box(Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/* ---------- Layout pieces ---------- */

@Composable
fun ScreenTitle(title: String, subtitle: String = "") {
    Column {
        Text(
            title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        if (subtitle.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() }
    )
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardSurface()),
        border = BorderStroke(1.dp, cardBorder())
    ) {
        Box(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun UsageBar(fraction: Float, over: Boolean, track: Color, fill: Color, overColor: Color) {
    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(track)) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .background(if (over) overColor else fill)
        )
    }
}

@Composable
fun StepperRow(label: String, note: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) { RowLabel(label, note) }
        OutlinedButton(
            onClick = onMinus,
            modifier = Modifier.size(38.dp),
            contentPadding = PaddingValues(0.dp),
            shape = RoundedCornerShape(10.dp)
        ) { Text("\u2212", fontSize = 20.sp) }
        Text(
            value,
            modifier = Modifier.widthIn(min = 68.dp),
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedButton(
            onClick = onPlus,
            modifier = Modifier.size(38.dp),
            contentPadding = PaddingValues(0.dp),
            shape = RoundedCornerShape(10.dp)
        ) { Text("+", fontSize = 20.sp) }
    }
}

@Composable
fun SwitchRow(label: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) { RowLabel(label, note) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


/* ---------- Hidden explanations, collapsible sections, font dropdown ---------- */

/**
 * A row's title. If there is an explanation it hides behind a small (i) beside the title instead of
 * taking up space under it. Used by [StepperRow] and [SwitchRow].
 */
@Composable
fun RowLabel(label: String, note: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (note.isNotEmpty()) InfoButton(note)
    }
}

/** A smaller grey label (14sp) with an optional (i). For the labels above a control, like "Font". */
@Composable
fun SubLabel(text: String, info: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (info != null) InfoButton(info)
    }
}

/**
 * Keeps a speech bubble inside the screen. It opens under the (i), shifted left if it would run off the
 * right edge, and flips above the (i) if there is no room below.
 */
private class BubblePosition(private val gapPx: Int, private val marginPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val x = anchorBounds.left.coerceIn(marginPx, maxX)
        var y = anchorBounds.bottom + gapPx
        if (y + popupContentSize.height > windowSize.height - marginPx) {
            y = (anchorBounds.top - gapPx - popupContentSize.height).coerceAtLeast(marginPx)
        }
        return IntOffset(x, y)
    }
}

/**
 * A small (i). Tap it to see [text] in a popup bubble, tap anywhere else to close it.
 * This is how descriptions are shown across the app: hidden by default, one tap away.
 */
@Composable
fun InfoButton(text: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    Box(modifier) {
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .clickable(onClickLabel = "Show explanation", role = Role.Button) { open = !open },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Info,
                contentDescription = "What does this mean?",
                tint = c.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        if (open) {
            Popup(
                popupPositionProvider = remember(density) {
                    with(density) { BubblePosition(gapPx = 4.dp.roundToPx(), marginPx = 16.dp.roundToPx()) }
                },
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.outline),
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text,
                        fontSize = 14.sp,
                        color = c.onSurface,
                        modifier = Modifier.widthIn(max = 280.dp).padding(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * A heading you tap to open or close. Closed by default, so a long screen reads as a short list.
 * The open or closed state survives rotating the phone. [info] adds an (i) beside the heading.
 */
@Composable
fun CollapsibleSection(
    title: String,
    info: String? = null,
    startOpen: Boolean = false,
    content: @Composable () -> Unit
) {
    var open by rememberSaveable(title) { mutableStateOf(startOpen) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Column(Modifier.fillMaxWidth().animateContentSize(animationSpec = androidx.compose.animation.core.tween(if (android.animation.ValueAnimator.areAnimatorsEnabled()) 300 else 0))) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                .clickable(
                    onClickLabel = if (open) "Close $title" else "Open $title",
                    role = Role.Button
                ) { open = !open },
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(title)
            if (info != null) InfoButton(info)
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp).rotate(turn)
            )
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Picks one of the font presets from a dropdown. Every name is shown in its own font. */
@Composable
fun FontDropdown(selectedId: String, onSelect: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val current = fontOf(selectedId)
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(shape).border(1.dp, c.outline, shape)
                .clickable(onClickLabel = "Choose a font", role = Role.Button) { open = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(current.label, fontFamily = current.family, fontSize = 16.sp, color = c.onSurface, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = c.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            FontChoices.forEach { f ->
                val selected = f.id == current.id
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                f.label, fontFamily = f.family, fontSize = 16.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = c.onSurface
                            )
                            Text(f.vibe, fontFamily = f.family, fontSize = 12.sp, color = c.onSurfaceVariant)
                        }
                    },
                    trailingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = "Selected", tint = c.primary) }
                    } else null,
                    onClick = { onSelect(f.id); open = false }
                )
            }
        }
    }
}

/* ---------- Pills (chips) ---------- */

data class PillColors(val fg: Color, val selFg: Color, val selBg: Color, val border: Color)

@Composable
fun mainPillColors(): PillColors {
    val c = MaterialTheme.colorScheme
    return PillColors(c.onSurfaceVariant, c.onPrimary, c.primary, controlOutline())
}

@Composable
fun Pill(text: String, selected: Boolean, colors: PillColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    // The outer modifiers give a 48dp touch target and tell TalkBack which option is chosen.
    Box(
        Modifier.minimumInteractiveComponentSize()
            .semantics { this.selected = selected }
            .clip(shape)
            .background(if (selected) colors.selBg else Color.Transparent)
            .border(1.dp, if (selected) colors.selBg else colors.border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.selFg else colors.fg
        )
    }
}

/* ---------- Tasks ---------- */

data class TaskColors(
    val text: Color,
    val muted: Color,
    val row: Color,
    val border: Color,
    val link: Color,
    val soon: Color,
    val over: Color
)

@Composable
fun mainTaskColors(): TaskColors {
    val c = MaterialTheme.colorScheme
    val soon = if (isDarkColors()) Color(0xFFD2B463) else Color(0xFF6E5414)
    return TaskColors(c.onSurface, c.onSurfaceVariant, c.surface, c.outline, linkColor(), soon, c.error)
}

@Composable
fun CheckCircle(done: Boolean, ring: Color, label: String, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.82f else 1f, androidx.compose.animation.core.tween(140), label = "pulse")
    val bg = androidx.compose.animation.animateColorAsState(if (done) accent else Color.Transparent, androidx.compose.animation.core.tween(150), label = "checkbg")
    // The circle stays 30dp; the toggleable box around it is 48dp so it is easy to hit, and TalkBack hears a checkbox.
    Box(
        Modifier.size(48.dp)
            .toggleable(
                value = done, interactionSource = interaction, indication = null,
                role = Role.Checkbox, onValueChange = { onClick() }
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
    Box(
        Modifier.size(30.dp).scale(scale)
            .clip(CircleShape)
            .background(bg.value)
            .border(2.dp, if (done) accent else ring, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.animation.AnimatedVisibility(visible = done, enter = androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(150)), exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(100))) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
        }
    }
    }
}

@Composable
fun TaskRow(
    task: Task,
    now: Long,
    colors: TaskColors,
    onToggle: () -> Unit,
    onEditDue: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    note: String? = null
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(shape)
            .background(colors.row).border(1.dp, colors.border, shape).animateContentSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (task.cat == Cat.IMPORTANT) Box(Modifier.width(4.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        else Spacer(Modifier.width(4.dp))
        Row(
            Modifier.weight(1f).padding(start = 0.dp, top = 2.dp, bottom = 2.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // A routine on a day it doesn't come up can't be ticked, and is greyed out.
            val notToday = task.cat == Cat.ROUTINE && !Schedule.listedToday(task, now)
            CheckCircle(task.done, colors.muted, task.name, if (notToday) ({}) else onToggle)
            Spacer(Modifier.width(3.dp))
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    task.name,
                    fontWeight = FontWeight.Medium,
                    color = if (task.done || notToday) colors.muted else colors.text,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null
                )
                if (task.cat == Cat.IMPORTANT) {
                    val due = task.due
                    if (due != null) {
                        val diff = due - now
                        val urgent = !task.done && diff < HOUR_MS
                        val c = if (task.done) colors.muted else if (diff < 0) colors.over else if (urgent) colors.soon else colors.muted
                        Text(
                            dueLabel(task, now),
                            fontSize = 14.sp,
                            color = c,
                            fontWeight = if (urgent) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = if (onEditDue != null && !task.done) Modifier.clickable(onClick = onEditDue) else Modifier
                        )
                    } else if (!task.done && task.startBy == null && onEditDue != null) {
                        Text(
                            "Add deadline or start time",
                            fontSize = 14.sp,
                            color = colors.link,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(onClick = onEditDue)
                        )
                    }
                    if (task.startBy != null && !task.done) {
                        Text(
                            Schedule.startLine(task, now),
                            fontSize = 14.sp,
                            color = colors.muted,
                            modifier = if (onEditDue != null) Modifier.clickable(onClick = onEditDue) else Modifier
                        )
                    }
                }
                if (task.cat == Cat.ROUTINE) {
                    if (Schedule.hasTime(task)) {
                        Text(
                            Schedule.routineLine(task, now),
                            fontSize = 14.sp,
                            color = colors.muted,
                            modifier = if (onEditDue != null && !task.done) Modifier.clickable(onClick = onEditDue) else Modifier
                        )
                    } else if (!task.done && onEditDue != null) {
                        Text(
                            "Add time",
                            fontSize = 14.sp,
                            color = colors.link,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable(onClick = onEditDue)
                        )
                    }
                    if (notToday) {
                        Schedule.countsFrom(task, now)?.let { Text("Next " + fmtAbs(it, now), fontSize = 14.sp, color = colors.muted) }
                    }
                }
                if (note != null) Text(note, fontSize = 14.sp, color = colors.muted)
            }
            if (onRemove != null) {
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove " + task.name, tint = colors.muted)
                }
            }
        }
    }
}

/* ---------- Deadline, start-by and routine schedule editors ---------- */

/**
 * Everything the add and edit forms collect about when a task matters. Which fields apply depends on the category:
 * important tasks use [due], [remindMin] and [startBy]; routines use [routineAt] and [repeatMask] (see [Schedule]).
 */
data class TaskPlan(
    val due: Long? = null,
    val remindMin: Int? = 60,
    val startBy: Long? = null,
    val routineAt: Long? = null,
    val repeatMask: Int = Schedule.EVERY_DAY
) {
    /** Why this can't be saved yet, or null if it can. */
    fun problem(cat: Cat): String? = when {
        cat == Cat.IMPORTANT && startBy != null && due != null && startBy > due -> "Start by is after the deadline."
        cat == Cat.ROUTINE && repeatMask == Schedule.ONCE && routineAt == null -> "Pick a date and time."
        cat == Cat.ROUTINE && routineAt == null && repeatMask != Schedule.EVERY_DAY -> "Pick a time for the days you chose."
        else -> null
    }
}

data class FormColors(
    val text: Color,
    val muted: Color,
    val fieldBorder: Color,
    val pill: PillColors,
    val buttonBg: Color,
    val buttonFg: Color
)

@Composable
fun mainFormColors(): FormColors {
    val c = MaterialTheme.colorScheme
    return FormColors(c.onSurface, c.onSurfaceVariant, controlOutline(), mainPillColors(), c.primary, c.onPrimary)
}

fun pickDateTime(ctx: Context, initial: Long, onPicked: (Long) -> Unit) {
    val c = Calendar.getInstance().apply { timeInMillis = initial }
    DatePickerDialog(
        ctx,
        { _, y, m, d ->
            TimePickerDialog(
                ctx,
                { _, hh, mm ->
                    val cal = Calendar.getInstance().apply {
                        set(y, m, d, hh, mm, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onPicked(cal.timeInMillis)
                },
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), DateFormat.is24HourFormat(ctx)
            ).show()
        },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).show()
}

private fun inOneHour(): Long = System.currentTimeMillis() + HOUR_MS

private fun tonight(): Long {
    val now = System.currentTimeMillis()
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 20); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    if (c.timeInMillis > now + 5 * MIN_MS) return c.timeInMillis
    c.set(Calendar.HOUR_OF_DAY, 23); c.set(Calendar.MINUTE, 59)
    return if (c.timeInMillis > now) c.timeInMillis else now + HOUR_MS
}

private fun tomorrowNine(): Long {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, 1)
    c.set(Calendar.HOUR_OF_DAY, 9); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

@Composable
fun DueEditor(draft: TaskPlan, onChange: (TaskPlan) -> Unit, colors: FormColors) {
    val ctx = LocalContext.current
    // Fixed when the form opens, so a tapped quick pill stays highlighted instead of drifting every recomposition.
    val in1h = remember { inOneHour() }
    val tonightAt = remember { tonight() }
    val tomorrowAt = remember { tomorrowNine() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Deadline", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
            InfoButton("The deadline for this task. You get a reminder before it, if you choose one.")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("In 1 hour", draft.due == in1h, colors.pill) { onChange(draft.copy(due = in1h)) }
            Pill("Tonight", draft.due == tonightAt, colors.pill) { onChange(draft.copy(due = tonightAt)) }
            Pill("Tomorrow 9 AM", draft.due == tomorrowAt, colors.pill) { onChange(draft.copy(due = tomorrowAt)) }
            val custom = draft.due != null && draft.due != in1h && draft.due != tonightAt && draft.due != tomorrowAt
            Pill("Pick date and time", custom, colors.pill) {
                pickDateTime(ctx, draft.due ?: inOneHour()) { ms -> onChange(draft.copy(due = ms)) }
            }
            Pill("No deadline", draft.due == null, colors.pill) { onChange(draft.copy(due = null)) }
        }
        val due = draft.due
        if (due != null) {
            Text(
                "Deadline: " + fmtAbs(due, System.currentTimeMillis()),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.text
            )
            Text("Remind me", fontSize = 12.sp, color = colors.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "1 hour before" to 60,
                    "15 min before" to 15,
                    "At the deadline" to 0,
                    "1 day before" to 1440
                ).forEach { (label, mins) ->
                    Pill(label, draft.remindMin == mins, colors.pill) { onChange(draft.copy(remindMin = mins)) }
                }
                Pill("No reminder", draft.remindMin == null, colors.pill) { onChange(draft.copy(remindMin = null)) }
            }
        }
    }
}

/** Opens a time picker (the phone's 12 or 24 hour style) for a time of day in minutes after midnight. */
fun pickTimeOfDay(ctx: Context, minutes: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(ctx, { _, h, m -> onPicked(h * 60 + m) }, minutes / 60, minutes % 60, DateFormat.is24HourFormat(ctx)).show()
}

/** Sets the hour and minute on [base] (or on now), keeping its date. */
private fun withTime(base: Long?, hour: Int, minute: Int): Long {
    val c = Calendar.getInstance().apply { timeInMillis = base ?: System.currentTimeMillis() }
    c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, minute); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

private fun hourOf(ms: Long): Int = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.HOUR_OF_DAY)
private fun minuteOf(ms: Long): Int = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.MINUTE)

/** "Start by" for an important task: it adds waiting time only after this moment, and you get a notification then. */
@Composable
fun StartByEditor(plan: TaskPlan, onChange: (TaskPlan) -> Unit, colors: FormColors) {
    val ctx = LocalContext.current
    // Fixed when the form opens, so a tapped quick pill stays highlighted.
    val in1h = remember { inOneHour() }
    val tonightAt = remember { tonight() }
    val tomorrowAt = remember { tomorrowNine() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Start by", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
            InfoButton("The task adds waiting time only after this time, and you get a notification then. With no start time it adds time right away.")
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("In 1 hour", plan.startBy == in1h, colors.pill) { onChange(plan.copy(startBy = in1h)) }
            Pill("Tonight", plan.startBy == tonightAt, colors.pill) { onChange(plan.copy(startBy = tonightAt)) }
            Pill("Tomorrow 9 AM", plan.startBy == tomorrowAt, colors.pill) { onChange(plan.copy(startBy = tomorrowAt)) }
            val custom = plan.startBy != null && plan.startBy != in1h && plan.startBy != tonightAt && plan.startBy != tomorrowAt
            Pill("Pick date and time", custom, colors.pill) {
                pickDateTime(ctx, plan.startBy ?: inOneHour()) { ms -> onChange(plan.copy(startBy = ms)) }
            }
            Pill("No start time", plan.startBy == null, colors.pill) { onChange(plan.copy(startBy = null)) }
        }
        plan.startBy?.let {
            Text("Start by: " + fmtAbs(it, System.currentTimeMillis()), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
        }
    }
}

/** A routine's repeat (every day, some days, or doesn't repeat) and its time. */
@Composable
fun RoutineEditor(plan: TaskPlan, onChange: (TaskPlan) -> Unit, colors: FormColors) {
    val ctx = LocalContext.current
    // 0 = every day, 1 = some days, 2 = doesn't repeat
    val mode = when (plan.repeatMask) { Schedule.EVERY_DAY -> 0; Schedule.ONCE -> 2; else -> 1 }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Repeat", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Every day", mode == 0, colors.pill) { onChange(plan.copy(repeatMask = Schedule.EVERY_DAY)) }
            Pill("Some days", mode == 1, colors.pill) { if (mode != 1) onChange(plan.copy(repeatMask = Schedule.WEEKDAYS)) }
            Pill("Doesn't repeat", mode == 2, colors.pill) { onChange(plan.copy(repeatMask = Schedule.ONCE)) }
        }
        if (mode == 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.values().forEach { d ->
                    val on = (plan.repeatMask and Schedule.bit(d)) != 0
                    Pill(d.getDisplayName(TextStyle.NARROW, Locale.getDefault()), on, colors.pill) {
                        val next = plan.repeatMask xor Schedule.bit(d)
                        if (next != Schedule.ONCE) onChange(plan.copy(repeatMask = next)) // always keep at least one day
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (mode == 2) "Date and time" else "Time", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
            InfoButton(
                if (mode == 2) "It stays in your list, marked done, after you finish it. It adds waiting time once this time has passed."
                else "On the days it comes up, the routine adds waiting time only after this time. With no time it adds time all day."
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (mode == 2) {
                Pill("In 1 hour", false, colors.pill) { onChange(plan.copy(routineAt = inOneHour())) }
                Pill("Tonight", false, colors.pill) { onChange(plan.copy(routineAt = tonight())) }
                Pill("Tomorrow 9 AM", false, colors.pill) { onChange(plan.copy(routineAt = tomorrowNine())) }
                Pill("Pick date and time", false, colors.pill) {
                    pickDateTime(ctx, plan.routineAt ?: inOneHour()) { ms -> onChange(plan.copy(routineAt = ms)) }
                }
            } else {
                listOf("8 AM" to 8, "12 PM" to 12, "6 PM" to 18).forEach { (label, hour) ->
                    val at = plan.routineAt
                    val selected = at != null && hourOf(at) == hour && minuteOf(at) == 0
                    Pill(label, selected, colors.pill) { onChange(plan.copy(routineAt = withTime(plan.routineAt, hour, 0))) }
                }
                Pill("Pick time", false, colors.pill) {
                    val base = plan.routineAt ?: System.currentTimeMillis()
                    TimePickerDialog(
                        ctx,
                        { _, h, m -> onChange(plan.copy(routineAt = withTime(plan.routineAt, h, m))) },
                        hourOf(base), minuteOf(base), DateFormat.is24HourFormat(ctx)
                    ).show()
                }
                Pill("No time", plan.routineAt == null, colors.pill) { onChange(plan.copy(routineAt = null)) }
            }
        }
        plan.routineAt?.let { at ->
            val line = if (mode == 2) "Once: " + fmtAbs(at, System.currentTimeMillis())
            else "At " + Schedule.timeText(at) + " \u00b7 " + Schedule.repeatLabel(plan.repeatMask)
            Text(line, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.text)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AddTaskForm(
    cats: List<Cat>,
    colors: FormColors,
    onAdd: (name: String, cat: Cat, plan: TaskPlan) -> Unit
) {
    var cat by remember { mutableStateOf(cats.first()) }
    var name by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf(TaskPlan()) }
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val problem = plan.problem(cat)

    fun submit() {
        val v = name.trim()
        if (v.isEmpty() || problem != null) return
        onAdd(v, cat, plan)
        name = ""
        plan = TaskPlan()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.forEach { c -> Pill(c.label, cat == c, colors.pill) { cat = c } }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) name = it },
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewRequester(bringIntoView)
                    // The keyboard takes a moment to slide up. Wait for it, then scroll the box above it.
                    .onFocusEvent { if (it.isFocused) scope.launch { delay(350); bringIntoView.bringIntoView() } },
                singleLine = true,
                placeholder = { Text("What needs doing?", color = colors.muted) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    focusedBorderColor = colors.buttonBg,
                    unfocusedBorderColor = colors.fieldBorder,
                    cursorColor = colors.text
                )
            )
            Button(
                onClick = { submit() },
                enabled = problem == null,
                colors = ButtonDefaults.buttonColors(containerColor = colors.buttonBg, contentColor = colors.buttonFg)
            ) { Text("Add") }
        }
        when (cat) {
            Cat.IMPORTANT -> {
                StartByEditor(plan, { plan = it }, colors)
                DueEditor(plan, { plan = it }, colors)
            }
            Cat.ROUTINE -> RoutineEditor(plan, { plan = it }, colors)
            Cat.OPTIONAL -> {}
        }
        problem?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.error) }
    }
}

/** Change when an existing task matters: deadline and start by for important tasks, time and repeat for routines. */
@Composable
fun EditTaskDialog(task: Task, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var plan by remember {
        mutableStateOf(TaskPlan(task.due, task.remindMin, task.startBy, task.routineAt, task.repeatMask))
    }
    val problem = plan.problem(task.cat)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (task.cat == Cat.ROUTINE) "Time and repeat" else "Deadline and start time") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(task.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (task.cat == Cat.ROUTINE) {
                    RoutineEditor(plan, { plan = it }, mainFormColors())
                } else {
                    StartByEditor(plan, { plan = it }, mainFormColors())
                    DueEditor(plan, { plan = it }, mainFormColors())
                }
                problem?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = problem == null, onClick = {
                Store.setPlan(ctx, task.id, plan.due, plan.remindMin, plan.startBy, plan.routineAt, plan.repeatMask)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun FreezeDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var mins by remember { mutableIntStateOf(30) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Freeze interruptions?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Guarded apps open with no pause. Your streak resets to 0 and today does not count.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15 to "15 min", 30 to "30 min", 60 to "1 hour").forEach { (m, label) ->
                        Pill(label, mins == m, mainPillColors()) { mins = m }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mins) }) { Text("Freeze", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
