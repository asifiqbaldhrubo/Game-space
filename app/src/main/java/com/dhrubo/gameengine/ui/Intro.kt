package com.dhrubo.gameengine.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** How far [t] is through the span [from]..[to], eased out. */
private fun part(t: Float, from: Float, to: Float): Float {
    val x = ((t - from) / (to - from)).coerceIn(0f, 1f)
    return 1f - (1f - x) * (1f - x) * (1f - x)
}

/** Opening screen: rings spin in, a sight locks on and the name rises. Tap to skip. */
@Composable
fun Intro(done: () -> Unit) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        time.animateTo(1f, tween(2400, easing = LinearEasing))
        done()
    }
    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = done),
        contentAlignment = Alignment.Center,
    ) {
        FlowBackground(Modifier.matchParentSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(220.dp).graphicsLayer {
                val grow = part(time.value, 0f, 0.4f)
                scaleX = 0.4f + 0.6f * grow
                scaleY = scaleX
                alpha = grow
            }) {
                val t = time.value
                val r = size.minDimension / 2
                val sweep = Brush.sweepGradient(listOf(Violet, Aqua, Pink, Violet))
                // Three rings tumbling in depth, settling flat.
                for (k in 0..2) {
                    val turn = (1f - part(t, 0f, 0.75f)) * (3f + k) * PI.toFloat() + k
                    val squash = 1f - (1f - part(t, 0f, 0.75f)) * (1f - kotlin.math.abs(cos(turn)))
                    val radius = r * (0.92f - k * 0.2f)
                    rotate(k * 60f + (1f - part(t, 0f, 0.75f)) * 200f) {
                        drawOval(sweep, Offset(center.x - radius, center.y - radius * squash),
                            Size(radius * 2, radius * 2 * squash), style = Stroke((5 - k).dp.toPx()), alpha = 0.9f - k * 0.2f)
                    }
                }
                // Four sight marks closing in.
                val lock = part(t, 0.3f, 0.68f)
                val gap = r * (0.95f - 0.72f * lock)
                for (i in 0..3) {
                    val a = i * PI.toFloat() / 2
                    val from = Offset(center.x + cos(a) * gap, center.y + sin(a) * gap)
                    val to = Offset(center.x + cos(a) * (gap + r * 0.2f), center.y + sin(a) * (gap + r * 0.2f))
                    drawLine(Color.White, from, to, 4.dp.toPx(), StrokeCap.Round, alpha = lock)
                }
                // Flash at the moment it locks.
                val hit = part(t, 0.66f, 0.95f)
                drawCircle(Color(0xFFFF5A5F), 6.dp.toPx() * lock)
                if (hit > 0f) drawCircle(Color.White, r * hit, style = Stroke(3.dp.toPx()), alpha = 1f - hit)
            }
            Spacer(Modifier.height(36.dp))
            Text("DHRUBO", fontSize = 40.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp,
                color = Color.White, modifier = Modifier.graphicsLayer {
                    val p = part(time.value, 0.45f, 0.75f)
                    alpha = p
                    translationY = (1f - p) * 40.dp.toPx()
                    rotationX = (1f - p) * 70f
                })
            Text("GAME ENGINE", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 7.sp,
                color = Aqua, modifier = Modifier.graphicsLayer {
                    val p = part(time.value, 0.58f, 0.88f)
                    alpha = p
                    translationY = (1f - p) * 26.dp.toPx()
                })
        }
    }
}
