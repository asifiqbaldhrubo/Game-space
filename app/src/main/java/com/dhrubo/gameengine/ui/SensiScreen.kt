package com.dhrubo.gameengine.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.permissions.PermissionManager
import com.dhrubo.gameengine.sensi.Device
import com.dhrubo.gameengine.sensi.GuideService
import com.dhrubo.gameengine.sensi.SensiEngine
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private val RING_COLORS = listOf(Color(0xFF0A84FF), Color(0xFF30D158), Color(0xFFFF453A), Color(0xFFFFD60A))

@Composable
fun Segments(labels: List<String>, selected: Int, pick: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Color(0x22FFFFFF)).padding(3.dp)) {
        labels.forEachIndexed { i, label ->
            Text(
                label, textAlign = TextAlign.Center, fontSize = 13.sp, maxLines = 1,
                fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f).clip(CircleShape)
                    .background(if (i == selected) Color(0x55FFFFFF) else Color.Transparent)
                    .clickable { pick(i) }.padding(vertical = 9.dp),
            )
        }
    }

@Composable
fun SensiScreen(version: Int, launch: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = Boost.prefs(context)
    var style by rememberSaveable { mutableIntStateOf(prefs.getInt("sensi.style", 0)) }
    var feel by rememberSaveable { mutableIntStateOf(1) }
    var ringStyle by rememberSaveable { mutableIntStateOf(prefs.getInt("sensi.ring", 0)) }
    var ringColor by rememberSaveable { mutableIntStateOf(prefs.getInt("sensi.color", 0)) }
    var run by rememberSaveable { mutableIntStateOf(0) }
    var shown by remember { mutableIntStateOf(if (run > 0) 99 else 0) }
    var device by remember { mutableStateOf<Device?>(null) }
    val allowed = remember(version) { PermissionManager.overlay(context) }

    LaunchedEffect(run) {
        if (run == 0) return@LaunchedEffect
        device = SensiEngine.scan(context)
        while (shown < 8) {
            delay(220)
            shown++
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Section("Your play") {
            Segments(SensiEngine.STYLES, style) { style = it; prefs.edit().putInt("sensi.style", it).apply() }
            Text("Where does your drag shot go?", color = Dim, fontSize = 13.sp)
            Segments(SensiEngine.FEELS, feel) { feel = it }
            Button(onClick = { shown = 0; run++ }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (run == 0) "Check my phone and generate" else "Check again", fontWeight = FontWeight.SemiBold)
            }
        }

        val d = device ?: return@Column
        val checks = listOf(
            "Model" to d.model,
            "System" to "${d.android} · ${d.chip}",
            "RAM" to String.format(Locale.US, "%.1f GB", d.ramGb),
            "Display" to "${d.width} × ${d.height}",
            "Screen size" to String.format(Locale.US, "%.2f in · %d ppi", d.inches, d.dpi.roundToInt()),
            "Refresh rate" to "${d.nowHz} Hz now · ${d.maxHz} Hz max",
            "Battery temperature" to d.temperature,
            "Thermal state" to d.thermal,
        )
        Section("Phone check") {
            checks.take(shown).forEach { Metric(it.first, "✓ ${it.second}") }
            if (shown < 8) LinearProgressIndicator(progress = { shown / 8f }, modifier = Modifier.fillMaxWidth())
        }
        if (shown < 8) return@Column

        val result = SensiEngine.generate(d, style, feel)
        Section("Sensitivity") {
            SensiEngine.NAMES.forEachIndexed { i, name -> Metric(name, "${result.values[i]}", result.values[i] / 200f) }
            Metric("Fire button size", "${result.fireSize}%", result.fireSize / 100f)
            Text("A starting point on the 0–200 scale. Test in Training and change 3–5 points at a time.", color = Dim, fontSize = 13.sp)
            FilledTonalButton(onClick = {
                val text = SensiEngine.NAMES.indices.joinToString("\n") { "${SensiEngine.NAMES[it]}: ${result.values[it]}" } +
                    "\nFire button size: ${result.fireSize}%"
                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Sensitivity", text))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.fillMaxWidth()) { Text("Copy values") }
        }

        Section("Fire button guide") {
            Text("Shows a ring over the game where your fire button could go. Open Custom HUD, drag your real button onto it, save, then tap Close.", color = Dim, fontSize = 13.sp)
            Segments(listOf("Ring", "Crosshair", "Glass"), ringStyle) { ringStyle = it; prefs.edit().putInt("sensi.ring", it).apply() }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                RING_COLORS.forEachIndexed { i, c ->
                    Box(Modifier.size(34.dp).clip(CircleShape).background(c)
                        .border(if (i == ringColor) 3.dp else 0.dp, if (i == ringColor) Color.White else c, CircleShape)
                        .clickable { ringColor = i; prefs.edit().putInt("sensi.color", i).apply() })
                }
            }
            if (!allowed) {
                Button(onClick = { PermissionManager.requestOverlay(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Allow display over other apps")
                }
            } else {
                fun guide() = context.startForegroundService(
                    Intent(context, GuideService::class.java)
                        .putExtra("right", result.fireRightMm).putExtra("bottom", result.fireBottomMm)
                        .putExtra("size", result.fireSize).putExtra("style", ringStyle)
                        .putExtra("color", RING_COLORS[ringColor].toArgb()),
                )
                listOf("com.dts.freefireth" to "Free Fire", "com.dts.freefiremax" to "Free Fire MAX")
                    .filter { context.packageManager.getLaunchIntentForPackage(it.first) != null }
                    .forEach { (pkg, name) ->
                        Button(onClick = { guide(); launch(pkg) }, modifier = Modifier.fillMaxWidth()) { Text("Show guide and open $name") }
                    }
                OutlinedButton(onClick = { guide() }, modifier = Modifier.fillMaxWidth()) { Text("Show guide only") }
            }
        }
    }
}
