package com.dhrubo.gameengine.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.random.Random

@Composable
fun TouchLabScreen() {
    var test by remember { mutableIntStateOf(0) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Chips(listOf("Multi-touch", "Tap test", "Swipe test"), test) { test = it }
        when (test) {
            0 -> MultiTouch()
            1 -> TapTest()
            else -> SwipeTest()
        }
    }
}

private val pad = Modifier.fillMaxSize().background(Panel).clipToBounds()

@Composable
private fun MultiTouch() {
    var points by remember { mutableStateOf(emptyList<Offset>()) }
    var most by remember { mutableIntStateOf(0) }
    Text("Fingers: ${points.size}   Most at once: $most")
    Canvas(pad.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                points = event.changes.filter { it.pressed }.map { it.position }
                most = maxOf(most, points.size)
                event.changes.forEach { it.consume() }
            }
        }
    }) {
        points.forEach { drawCircle(Cyan, 40.dp.toPx(), it, alpha = 0.6f) }
    }
}

@Composable
private fun TapTest() {
    var target by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    var shown by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var hits by remember { mutableIntStateOf(0) }
    var misses by remember { mutableIntStateOf(0) }
    var total by remember { mutableLongStateOf(0) }
    Text("Hits $hits   Misses $misses   Average ${if (hits == 0) 0 else total / hits} ms")
    Canvas(pad.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val down = awaitPointerEvent().changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                val centre = Offset(target.x * size.width, target.y * size.height)
                if ((down.position - centre).getDistance() <= 36.dp.toPx()) {
                    hits++
                    total += SystemClock.uptimeMillis() - shown
                    target = Offset(0.1f + Random.nextFloat() * 0.8f, 0.1f + Random.nextFloat() * 0.8f)
                    shown = SystemClock.uptimeMillis()
                } else misses++
            }
        }
    }) {
        drawCircle(Cyan, 28.dp.toPx(), Offset(target.x * size.width, target.y * size.height))
    }
}

@Composable
private fun SwipeTest() {
    var trail by remember { mutableStateOf(emptyList<Offset>()) }
    var info by remember { mutableStateOf("Swipe in the box") }
    Text(info)
    Canvas(pad.pointerInput(Unit) {
        var began = 0L
        var length = 0f
        awaitPointerEventScope {
            while (true) {
                val c = awaitPointerEvent().changes.first()
                if (c.pressed && !c.previousPressed) {
                    trail = listOf(c.position)
                    began = c.uptimeMillis
                    length = 0f
                } else if (c.pressed) {
                    length += (c.position - c.previousPosition).getDistance()
                    trail = trail + c.position
                } else if (c.previousPressed) {
                    val ms = (c.uptimeMillis - began).coerceAtLeast(1)
                    info = "${length.toInt()} px in $ms ms, ${(length * 1000 / ms).toInt()} px/s, ${trail.size} samples"
                }
                c.consume()
            }
        }
    }) {
        trail.zipWithNext().forEach { (a, b) -> drawLine(Cyan, a, b, 6.dp.toPx()) }
        trail.lastOrNull()?.let { drawCircle(Color.White, 8.dp.toPx(), it) }
    }
}
