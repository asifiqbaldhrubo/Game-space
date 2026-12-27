package com.dhrubo.gameengine.ui

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Original 3D battle-zone backdrop: moving ground, safe zone, airdrop and embers. */
@Composable
fun Modifier.battleScene(): Modifier {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = 0L
        while (true) withFrameNanos {
            if (start == 0L) start = it
            time.floatValue = (it - start) / 1_000_000_000f
        }
    }
    return drawBehind { scene(time.floatValue) }
}

private fun DrawScope.scene(t: Float) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.46f
    drawRect(Brush.verticalGradient(
        0f to Color(0xFF090A1C), 0.34f to Color(0xFF2A1245), 0.46f to Color(0xFF8A3A2E),
        0.47f to Color(0xFF150C18), 1f to Color(0xFF05040A)))

    // A point on the ground: x sideways, z away from the camera.
    fun ground(x: Float, z: Float) = Offset(w / 2 + x / z * w * 0.9f, horizon + 0.9f / z * h * 0.22f)

    val grid = Color(0xFFFF8A3D)
    for (i in -8..8) drawLine(grid.copy(alpha = 0.16f), ground(i * 0.6f, 0.45f), ground(i * 0.6f, 9f), 2f)
    for (i in 0 until 14) {
        val z = 0.45f + ((i * 0.6f - t * 0.7f) % 8.4f + 8.4f) % 8.4f
        drawLine(grid.copy(alpha = (0.28f - z * 0.028f).coerceAtLeast(0.03f)), ground(-4.8f, z), ground(4.8f, z), 2f)
    }

    // Safe zone ring lying on the ground, slowly closing and opening.
    val radius = 1.15f + 0.35f * sin(t * 0.5f)
    val ring = Path()
    for (i in 0..60) {
        val a = i / 60f * 2 * PI.toFloat()
        val p = ground(cos(a) * radius, 2.4f + sin(a) * radius)
        if (i == 0) ring.moveTo(p.x, p.y) else ring.lineTo(p.x, p.y)
    }
    drawPath(ring, Aqua.copy(alpha = 0.18f), style = Stroke(16f))
    drawPath(ring, Aqua.copy(alpha = 0.75f), style = Stroke(3f))

    crate(t, Offset(w * 0.78f, h * (0.13f + 0.015f * sin(t * 0.9f))), w * 0.085f)

    for (i in 0 until 34) {
        val seed = i * 0.6180339f % 1f
        val rise = (t * (0.025f + seed * 0.05f) + i * 0.137f) % 1f
        val x = ((seed * 7.3f) % 1f) * w + sin(t + i) * 18f
        drawCircle(
            if (i % 3 == 0) Color(0xFFFFD166) else Color(0xFFFF7A45), 2f + seed * 4f,
            Offset(x, h * (1f - rise)), alpha = 0.55f * sin(rise * PI.toFloat()),
        )
    }
}

/** A spinning supply box under a parachute, projected from real 3D corners. */
private fun DrawScope.crate(t: Float, at: Offset, s: Float) {
    val spin = t * 0.7f
    val corners = List(8) { i ->
        val x = if (i and 1 == 0) -1f else 1f
        val y = if (i and 2 == 0) -1f else 1f
        val z = if (i and 4 == 0) -1f else 1f
        val rx = x * cos(spin) - z * sin(spin)
        val rz = x * sin(spin) + z * cos(spin)
        val ty = y * cos(0.35f) - rz * sin(0.35f)
        val tz = y * sin(0.35f) + rz * cos(0.35f)
        val k = 4f / (4f + tz)
        Triple(at.x + rx * s * k, at.y - ty * s * k, tz)
    }
    fun o(i: Int) = Offset(corners[i].first, corners[i].second)
    val faces = listOf(
        listOf(0, 1, 3, 2), listOf(4, 5, 7, 6), listOf(0, 1, 5, 4),
        listOf(2, 3, 7, 6), listOf(0, 2, 6, 4), listOf(1, 3, 7, 5),
    )
    // Far faces first, so near ones cover them.
    faces.sortedByDescending { f -> f.sumOf { corners[it].third.toDouble() } }.forEach { f ->
        val depth = f.sumOf { corners[it].third.toDouble() }.toFloat() / 4f
        val path = Path().apply {
            moveTo(o(f[0]).x, o(f[0]).y)
            f.drop(1).forEach { lineTo(o(it).x, o(it).y) }
            close()
        }
        val light = (0.6f - depth * 0.25f).coerceIn(0.25f, 0.9f)
        drawPath(path, Color(0.95f * light, 0.45f * light, 0.1f * light, 0.92f))
        drawPath(path, Color(0xFFFFD166), style = Stroke(2.5f))
    }
    val top = at.y - s * 3.1f
    drawArc(Color(0xCCFF5A5F), 180f, 180f, true, Offset(at.x - s * 2f, top), Size(s * 4f, s * 2.4f))
    for (i in listOf(2, 3, 6, 7)) {
        drawLine(Color(0x99FFFFFF), o(i), Offset(at.x + (o(i).x - at.x) * 1.9f, top + s * 1.2f), 2f, StrokeCap.Round)
    }
}
