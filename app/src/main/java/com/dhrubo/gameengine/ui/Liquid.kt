package com.dhrubo.gameengine.ui

import androidx.compose.foundation.border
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

val Violet = Color(0xFF8B7CFF)
val Aqua = Color(0xFF40E0FF)
val Pink = Color(0xFFFF6FB5)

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
                drawRect(Brush.linearGradient(colors + colors.first(), Offset(start, 0f), Offset(start + size.width * 2, size.height)), alpha = 0.78f)
                drawRect(Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color.Transparent), endY = size.height * 0.55f))
            }
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xB3FFFFFF), Color(0x26FFFFFF))), CircleShape)
            .clickable(source, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

/** Small glass pill for secondary actions. */
@Composable
fun GlassButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.glass(CircleShape).clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 13.dp),
    contentAlignment = Alignment.Center,
) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
