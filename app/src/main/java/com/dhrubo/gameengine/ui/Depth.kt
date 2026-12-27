package com.dhrubo.gameengine.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Leans the element towards the finger. It only watches touches, so clicks and scrolling still work. */
@Composable
fun Modifier.tilt3d(strength: Float = 6f): Modifier {
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    val ax by animateFloatAsState(x, spring(0.45f, 300f), label = "tiltX")
    val ay by animateFloatAsState(y, spring(0.45f, 300f), label = "tiltY")
    return graphicsLayer {
        rotationX = ax
        rotationY = ay
        cameraDistance = 14f * density
    }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            y = (down.position.x / size.width - 0.5f) * strength * 2
            x = -(down.position.y / size.height - 0.5f) * strength
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val moved = event.changes.any { it.isConsumed }
                if (moved) { x = 0f; y = 0f }
            } while (event.changes.any { it.pressed })
            x = 0f
            y = 0f
        }
    }
}

/** Swings the element up into place, one after another down a list. */
@Composable
fun Modifier.flipIn(index: Int): Modifier {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 70L)
        p.animateTo(1f, spring(0.65f, 220f))
    }
    return graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        rotationX = (1f - v) * -55f
        translationY = (1f - v) * 90f
        cameraDistance = 14f * density
    }
}

@Composable
fun Segments(labels: List<String>, selected: Int, pick: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Color(0x22FFFFFF)).padding(3.dp)) {
        labels.forEachIndexed { i, label ->
            val fill by androidx.compose.animation.animateColorAsState(
                if (i == selected) Violet else Color.Transparent, label = "segment")
            Text(
                label, textAlign = TextAlign.Center, fontSize = 12.sp, maxLines = 1,
                fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f).clip(CircleShape).background(fill)
                    .clickable { pick(i) }.padding(vertical = 10.dp),
            )
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(labels: List<String>, selected: Int, pick: (Int) -> Unit) =
    FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            androidx.compose.material3.FilterChip(selected = i == selected, onClick = { pick(i) }, label = { Text(label) })
        }
    }
