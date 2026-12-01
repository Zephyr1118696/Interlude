package com.interlude.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The interactive tour: a dim overlay with a hole around a real part of the app, and a small card that explains it.
 * The steps themselves are in [Onboarding.tour] (tested). Screens mark what can be highlighted with [tourTarget].
 *
 * Tapping the highlighted tab does what Next does: it opens that tab and moves on. Taps anywhere else on the dim area do nothing,
 * so the tour can only be left with Skip or by finishing. If a target has not been measured yet the card is simply centred.
 */
class TourTargets {
    val bounds = mutableStateMapOf<String, Rect>()
}

val LocalTourTargets = compositionLocalOf { TourTargets() }

/** Marks this part of the screen as something the tour can point at, under the name [id]. */
fun Modifier.tourTarget(id: String): Modifier = composed {
    val targets = LocalTourTargets.current
    onGloballyPositioned { targets.bounds[id] = it.boundsInRoot() }
}

@Composable
fun TourOverlay(step: Int, onStep: (Int) -> Unit, onOpenTab: (Int) -> Unit, onEnd: () -> Unit) {
    val s = Onboarding.tour[step]
    val rect = if (s.target.isEmpty()) null else LocalTourTargets.current.bounds[s.target]
    val c = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val last = step == Onboarding.tour.lastIndex
    val highlight = c.secondary
    // Ignore taps while a step change is pending, so a quick double tap cannot skip a step.
    var advancing by remember { mutableStateOf(false) }
    LaunchedEffect(step) { advancing = false }

    fun next() {
        if (advancing) return
        advancing = true
        s.tapTab?.let(onOpenTab)
        if (last) onEnd() else onStep(step + 1)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenH = with(density) { maxHeight.toPx() }
        val pad = with(density) { 6.dp.toPx() }
        val gap = with(density) { 12.dp.toPx() }
        // Keep the card on screen even when the highlight is tall or sits near an edge.
        val maxPad = screenH * 0.45f

        Canvas(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .pointerInput(step, rect) {
                    detectTapGestures { p ->
                        // Only the highlighted part answers a tap. It does what Next does.
                        if (rect != null && rect.inflate(pad).contains(p)) next()
                    }
                }
        ) {
            drawRect(Color.Black.copy(alpha = 0.7f))
            if (rect != null) {
                val topLeft = Offset(rect.left - pad, rect.top - pad)
                val size = Size(rect.width + 2 * pad, rect.height + 2 * pad)
                val corner = CornerRadius(16.dp.toPx())
                drawRoundRect(Color.Black, topLeft, size, corner, blendMode = BlendMode.Clear)
                drawRoundRect(highlight, topLeft, size, corner, style = Stroke(3.dp.toPx()))
            }
        }

        // The card goes above the highlight when it is in the lower half of the screen, below it otherwise.
        val cardModifier = when {
            rect == null -> Modifier.align(Alignment.Center)
            rect.center.y < screenH / 2f -> {
                val top = (rect.bottom + pad + gap).coerceAtMost(maxPad)
                Modifier.align(Alignment.TopCenter).padding(top = with(density) { top.toDp() })
            }
            else -> {
                val bottom = (screenH - rect.top + pad + gap).coerceAtMost(maxPad)
                Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { bottom.toDp() })
            }
        }
        Surface(
            modifier = cardModifier.padding(horizontal = 20.dp).widthIn(max = 420.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            color = c.inverseSurface
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("${step + 1} of ${Onboarding.tour.size}", fontSize = 12.sp, color = c.inverseOnSurface.copy(alpha = 0.7f))
                Spacer(Modifier.height(4.dp))
                Text(s.text, fontSize = 14.sp, color = c.inverseOnSurface)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onEnd) { Text("Skip tour", color = c.inverseOnSurface.copy(alpha = 0.8f)) }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { next() }) { Text(if (last) "Done" else "Next") }
                }
            }
        }
    }
}
