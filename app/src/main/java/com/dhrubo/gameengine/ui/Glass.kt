package com.dhrubo.gameengine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val FILL = Brush.linearGradient(
    0f to Color(0x24FFFFFF), 0.35f to Color(0x0DFFFFFF), 0.7f to Color(0x06FFFFFF), 1f to Color(0x17FFFFFF),
)
private val RIM = Brush.linearGradient(
    0f to Color(0xA6FFFFFF), 0.28f to Color(0x1FFFFFFF), 0.72f to Color(0x14FFFFFF), 1f to Color(0x66FFFFFF),
)

/** Clear glass: a faint fill, light caught on two corners and a thin bright rim. */
fun Modifier.glass(shape: Shape, tint: Color = Color.Transparent): Modifier =
    clip(shape).background(tint).background(FILL).border(1.dp, RIM, shape)
