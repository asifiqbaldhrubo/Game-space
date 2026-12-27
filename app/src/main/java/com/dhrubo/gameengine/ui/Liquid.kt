package com.dhrubo.gameengine.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val Violet = Color(0xFF8B7CFF)
val Aqua = Color(0xFF40E0FF)
val Pink = Color(0xFFFF6FB5)

/** Slow drifting colour behind the glass. Only the draw step repeats, so it stays cheap. */
@Composable
fun Modifier.aurora(): Modifier {
    val turn = rememberInfiniteTransition(label = "aurora").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "turn")
    return drawBehind {
        val t = turn.value
        drawRect(Color(0xFF07060F))
        fun blob(color: Color, x: Float, y: Float) {
            val centre = Offset(size.width * x, size.height * y)
            drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), centre, size.width), size.width, centre)
        }
        blob(Violet.copy(alpha = 0.34f), 0.15f + 0.2f * cos(t), 0.12f + 0.06f * sin(t))
        blob(Aqua.copy(alpha = 0.18f), 0.95f + 0.15f * sin(t), 0.45f + 0.1f * cos(t))
        blob(Pink.copy(alpha = 0.20f), 0.25f + 0.25f * sin(t), 0.92f + 0.05f * cos(t))
    }
}

/** Pill button with flowing colour that springs when pressed. */
@Composable
fun LiquidButton(label: String, modifier: Modifier = Modifier, colors: List<Color> = listOf(Violet, Aqua), onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.45f), label = "press")
    val flow = rememberInfiniteTransition(label = "flow").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "x")
    Box(
        modifier.fillMaxWidth().height(56.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
            .drawBehind {
                val start = -size.width * flow.value
                drawRect(Brush.linearGradient(colors + colors.first(), Offset(start, 0f), Offset(start + size.width * 2, size.height)))
                drawRect(Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color.Transparent), endY = size.height * 0.55f))
            }
            .clickable(source, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

/** Small glass pill for secondary actions. */
@Composable
fun GlassButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.clip(CircleShape).background(Color(0x22FFFFFF)).clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 13.dp),
    contentAlignment = Alignment.Center,
) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
