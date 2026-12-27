package com.dhrubo.gameengine.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

val Cyan = Color(0xFF8B7CFF)
val Graphite = Color(0xFF07060F)
val Panel = Color(0xFF1C1C1E)
val Dim = Color(0xFFAEAEB8)

@Composable
fun EngineTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Cyan, onPrimary = Color.White, background = Graphite, surface = Panel,
        surfaceVariant = Panel, secondaryContainer = Color(0x33FFFFFF), onSecondaryContainer = Color.White,
        onBackground = Color(0xFFF5F5F7), onSurface = Color(0xFFF5F5F7),
    ),
    content = content,
)

/** Frosted card: translucent fill with a bright top rim. */
@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth()) {
    Text(
        title, color = Color(0xFFF5F5F7), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, bottom = 7.dp),
    )
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth().tilt3d(3f).animateContentSize(spring(0.8f, 380f)).clip(shape)
            .background(Color(0xB3120F22))
            .background(Brush.verticalGradient(listOf(Color(0x2BFFFFFF), Color(0x12FFFFFF))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x0FFFFFFF))), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun Metric(label: String, value: String, fraction: Float? = null) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, color = Dim)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
    if (fraction != null) {
        LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
    }
}

/** A counter that advances every [ms], so readings refresh. */
@Composable
fun ticker(ms: Long = 1500): Int {
    var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(ms) {
        while (true) {
            delay(ms)
            n++
        }
    }
    return n
}
