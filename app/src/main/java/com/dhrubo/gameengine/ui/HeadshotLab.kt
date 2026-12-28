package com.dhrubo.gameengine.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhrubo.gameengine.sensi.Coach

private data class Drill(val name: String, val range: String, val tip: String)

private val DRILLS = listOf(
    Drill("Drag", Coach.NEAR, "Start on the upper chest. Fire and swipe up once, smoothly."),
    Drill("One tap", Coach.NEAR, "Pause your movement, tap once, let the gun settle before the next tap."),
    Drill("2nd shot", Coach.NEAR, "After the first shot, lift your thumb, aim at the neck again, then fire."),
    Drill("Scoped", Coach.SCOPE, "Fire short bursts and pull down gently to hold the head."),
)

/** The player taps where the shots landed; high and low tune the sensitivity. */
@Composable
fun HeadshotLab(report: (String, Int) -> Unit) {
    var picked by rememberSaveable { mutableIntStateOf(0) }
    var advice by rememberSaveable { mutableStateOf("") }
    val drill = DRILLS[picked]

    DRILLS.indices.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { i ->
                val label = if (i == picked) "● ${DRILLS[i].name}" else DRILLS[i].name
                GlassButton(label, Modifier.weight(1f)) { picked = i; advice = "" }
            }
        }
    }
    Text(drill.tip, fontSize = 13.sp)
    Text("Try 10 shots in the training ground, then tap where most landed.", color = Dim, fontSize = 13.sp)

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(220.dp, 260.dp).pointerInput(picked) {
            detectTapGestures { at ->
                val x = at.x / size.width
                val y = at.y / size.height
                when {
                    y < 0.12f -> { report(drill.range, Coach.HIGH); advice = "Over the head: sensitivity lowered." }
                    x < 0.3f -> advice = "Left of the head: move the crosshair right before firing. Sensitivity unchanged."
                    x > 0.7f -> advice = "Right of the head: move the crosshair left before firing. Sensitivity unchanged."
                    y < 0.4f -> { report(drill.range, Coach.GOOD); advice = "Headshot. Keep this setting." }
                    else -> { report(drill.range, Coach.LOW); advice = "Body hit: sensitivity raised." }
                }
            }
        }) {
            val w = size.width
            val h = size.height
            drawCircle(Color(0xFFFF453A), w * 0.16f, Offset(w / 2, h * 0.26f))
            drawRoundRect(Aqua.copy(alpha = 0.35f), Offset(w * 0.3f, h * 0.42f), Size(w * 0.4f, h * 0.56f), CornerRadius(w * 0.1f))
        }
    }
    Text("Top = over the head · red = head · blue = body", color = Dim, fontSize = 12.sp)
    if (advice.isNotEmpty()) Text(advice, fontWeight = FontWeight.SemiBold)
}
