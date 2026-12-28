package com.dhrubo.gameengine.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.sin

/**
 * Soft flowing light, silk waves and drifting embers. It draws on its own layer, so the pages
 * above are not redrawn each frame.
 */
@Composable
fun FlowBackground(modifier: Modifier) {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var start = 0L
        while (true) withFrameNanos {
            if (start == 0L) start = it
            time.floatValue = (it - start) / 1_000_000_000f
        }
    }
    // Built once and moved around; making gradients every frame costs smoothness.
    val glows = remember {
        listOf(Color(0xFF6C4DFF), Color(0xFF00C2E8), Color(0xFFFF4F8B), Color(0xFFFF8A3D)).map {
            Brush.radialGradient(listOf(it.copy(alpha = 0.55f), it.copy(alpha = 0.18f), Color.Transparent), Offset.Zero, 100f)
        }
    }
    val silks = remember {
        listOf(Violet, Aqua, Pink).map {
            Brush.horizontalGradient(listOf(Color.Transparent, it.copy(alpha = 0.22f), Color.Transparent))
        }
    }
    val path = remember { Path() }

    Canvas(modifier.graphicsLayer { }) {
        val t = time.floatValue
        val w = size.width
        val h = size.height
        drawRect(Color(0xFF07060F))

        fun glow(i: Int, x: Float, y: Float, r: Float) = translate(w * x, h * y) {
            scale(w * r / 100f, Offset.Zero) { drawCircle(glows[i], 100f, Offset.Zero) }
        }
        glow(0, 0.15f + 0.18f * sin(t * 0.23f), 0.14f + 0.07f * sin(t * 0.31f), 1.0f)
        glow(1, 0.92f + 0.12f * sin(t * 0.19f + 2f), 0.38f + 0.10f * sin(t * 0.27f + 1f), 0.85f)
        glow(2, 0.12f + 0.20f * sin(t * 0.17f + 4f), 0.70f + 0.08f * sin(t * 0.21f + 3f), 0.85f)
        glow(3, 0.80f + 0.15f * sin(t * 0.21f + 1f), 0.95f + 0.04f * sin(t * 0.33f), 0.8f)

        // Silk ribbons: two sine edges at different speeds give the folded, deep look.
        silks.forEachIndexed { k, silk ->
            val base = h * (0.42f + k * 0.17f)
            path.rewind()
            for (i in 0..24) {
                val x = w * i / 24f
                val y = base + sin(i * 0.27f + t * 0.45f + k * 2f) * h * 0.055f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            for (i in 24 downTo 0) {
                val y = base + h * 0.05f + sin(i * 0.33f + t * 0.62f + k) * h * 0.06f
                path.lineTo(w * i / 24f, y)
            }
            path.close()
            drawPath(path, silk)
        }

        // Tilted orbit rings turning slowly.
        for (k in 0..1) {
            val centre = Offset(w * (0.78f - k * 0.55f), h * (0.22f + k * 0.56f))
            rotate(t * (7f - k * 12f), centre) {
                val wide = w * (0.62f + k * 0.1f)
                val tall = wide * (0.34f + 0.06f * sin(t * 0.4f + k))
                drawOval(Color.White.copy(alpha = 0.08f), Offset(centre.x - wide / 2, centre.y - tall / 2),
                    Size(wide, tall), style = Stroke(2.5f))
            }
        }

        for (i in 0 until 22) {
            val seed = i * 0.6180339f % 1f
            val rise = (t * (0.012f + seed * 0.025f) + i * 0.137f) % 1f
            val x = ((seed * 7.3f) % 1f) * w + sin(t * 0.6f + i) * 24f
            drawCircle(
                if (i % 3 == 0) Color(0xFFFFD166) else Color(0xFFFF8A5B), 1.5f + seed * 3.5f,
                Offset(x, h * (1f - rise)), alpha = 0.6f * sin(rise * PI.toFloat()),
            )
        }
    }
}
