package com.dhrubo.gameengine.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

val Cyan = Color(0xFF22D3EE)
val Graphite = Color(0xFF0E1116)
val Panel = Color(0xFF171B22)
val Dim = Color(0xFF9AA4B2)

@Composable
fun EngineTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Cyan, onPrimary = Color(0xFF00202A), background = Graphite, surface = Panel,
        surfaceVariant = Panel, secondaryContainer = Color(0xFF123843),
    ),
    content = content,
)

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) = Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = Panel),
    border = BorderStroke(1.dp, Color(0x22FFFFFF)),
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        content()
    }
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
