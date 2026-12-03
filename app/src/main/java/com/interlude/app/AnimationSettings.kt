package com.interlude.app

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Settings > Look > Animations. Two choices, each with a live preview, so nobody has to guess what a name means:
 * - the task checkbox: three tiles, each with its own checkbox that plays that style when tapped;
 * - the pause reminder: the real reminder card plays in a frame, with Replay.
 */
@Composable
fun AnimationSettings(
    tickAnim: String,
    reminderAnim: String,
    onTick: (String) -> Unit,
    onReminder: (String) -> Unit
) {
    val c = MaterialTheme.colorScheme
    Column {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            Text(
                "Animations are turned off on your phone, so these change instantly.",
                fontSize = 12.sp, color = c.onSurfaceVariant
            )
            Gap(12)
        }
        SubLabel(
            "Task checkbox",
            "What the circle does when you tick a task. Tap an option to choose it and watch it play. " +
                "After a tick the task waits a moment, then slides to its new place in the list. " +
                "Ticking also gives a light tap if your phone's touch feedback is on."
        )
        Gap(8)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TickStyles.forEach { style ->
                TickTile(style, selected = tickAnim == style.id, modifier = Modifier.weight(1f)) { onTick(style.id) }
            }
        }
        Gap(20)
        Rule()
        Gap(20)
        ReminderPicker(reminderAnim, onReminder)
    }
}

/** One checkbox style: a live checkbox on top, its name and a few words below. The whole tile is one radio button. */
@Composable
private fun TickTile(style: TickStyle, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // Starts ticked, so nothing moves until the user taps: the first composition never plays an animation.
    var done by remember { mutableStateOf(true) }
    val shape = RoundedCornerShape(14.dp)
    val play: () -> Unit = {
        onPick()
        scope.launch {
            done = false
            delay(260)
            done = true
        }
    }
    Column(
        modifier
            .clip(shape)
            .border(2.dp, if (selected) c.primary else c.outline, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = play)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // The demo checkbox also plays on a tap. Its own accessibility info is dropped: the tile is the control.
        Box(Modifier.clearAndSetSemantics { }) {
            CheckCircle(done, c.outline, "", onClick = play, style = style.id)
        }
        Text(
            style.label, fontSize = 14.sp, color = c.onSurface, textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
        Text(style.note, fontSize = 12.sp, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

private class ReminderChoice(val id: String, val label: String, val note: String)

private val ReminderChoices = listOf(
    ReminderChoice("circle", "Circle", "A spinning circle that opens into the card"),
    ReminderChoice("rectangle", "Rectangle", "The card is there from the start; its icon spins"),
    ReminderChoice("pulse", "Pulse", "The icon beats once, then the card opens")
)

/** Choose how the pause reminder appears, with the real card playing in a frame below. */
@Composable
private fun ReminderPicker(current: String, onPick: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    // Changing this restarts the preview: it plays on every choice and on Replay.
    var plays by remember { mutableIntStateOf(0) }
    val choice = ReminderChoices.firstOrNull { it.id == current } ?: ReminderChoices.first()

    SubLabel("Pause reminder", "How the reminder card appears on a time check. The preview is the real card.")
    Gap(8)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ReminderChoices.forEach { r ->
            Pill(r.label, current == r.id, mainPillColors()) {
                onPick(r.id)
                plays++
            }
        }
    }
    Gap(6)
    Text(choice.note, fontSize = 12.sp, color = c.onSurfaceVariant)
    Gap(12)
    // The real overlay dims the app behind the card. The frame does the same, so the card looks as it will.
    Box(
        Modifier.fillMaxWidth().heightIn(min = 300.dp)
            .clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.6f))
            .padding(16.dp)
            .semantics { contentDescription = "Preview of the ${choice.label} reminder animation" },
        contentAlignment = Alignment.Center
    ) {
        key(choice.id, plays) { ReminderCard("You've been using Social for 12m nonstop", choice.id) { } }
    }
    TextButton(onClick = { plays++ }, modifier = Modifier.padding(top = 4.dp)) { Text("Replay") }
}
