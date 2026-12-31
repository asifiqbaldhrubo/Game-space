package com.dhrubo.gameengine.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhrubo.gameengine.engine.Boost

private data class Setting(val name: String, val options: List<String>, val mine: String)

private val OFF_ON = listOf("Off", "On")

/** The Display page of Free Fire, starting from the values the owner plays with. */
private val SETTINGS = listOf(
    Setting("Graphics", listOf("Smooth", "Standard", "Ultra", "Max"), "Ultra"),
    Setting("Performance Mode", OFF_ON, "Off"),
    Setting("High Res.", listOf("Normal", "High"), "Normal"),
    Setting("Shadow", OFF_ON, "Off"),
    Setting("Filter", listOf("Classic", "Bright", "Vivid", "Ocean"), "Classic"),
    Setting("High FPS", listOf("Normal", "Enhanced", "High"), "High"),
    Setting("Frame Rate Boost", OFF_ON, "On"),
    Setting("Minimap", listOf("North Up", "Rotating"), "Rotating"),
    Setting("HD Texture", OFF_ON, "On"),
    Setting("Visual Effects", OFF_ON, "On"),
)

@Composable
fun GameSettings() {
    val context = LocalContext.current
    val prefs = Boost.prefs(context)
    Text("Your Display settings, saved here to compare. Change them inside Free Fire; this list doesn't.", color = Dim, fontSize = 13.sp)
    SETTINGS.forEach { s ->
        var value by remember { mutableStateOf(prefs.getString("gfx.${s.name}", s.mine) ?: s.mine) }
        Text(s.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().glass(CircleShape).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            s.options.forEach { option ->
                Box(
                    Modifier.weight(1f).height(34.dp).clip(CircleShape)
                        .background(if (option == value) Violet else Color.Transparent)
                        .clickable { value = option; prefs.edit().putString("gfx.${s.name}", option).apply() },
                    contentAlignment = Alignment.Center,
                ) { Text(option, fontSize = 12.sp, maxLines = 1) }
            }
        }
    }
}
