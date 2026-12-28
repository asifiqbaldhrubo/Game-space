package com.dhrubo.gameengine.ui

import kotlinx.coroutines.launch
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.engine.Shell
import com.dhrubo.gameengine.permissions.PermissionManager
import com.dhrubo.gameengine.sensi.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val LIQUIDS = listOf(Violet to Aqua, Color(0xFFFF453A) to Color(0xFFFFB340), Color(0xFF30D158) to Color(0xFF64E6FF))

@Composable
fun SensiScreen(version: Int, launch: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = Boost.prefs(context)
    var ready by rememberSaveable { mutableStateOf(prefs.getBoolean("sensi.done", false)) }
    var scanning by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) }
    var near by remember { mutableStateOf(Coach.state(context, Coach.NEAR)) }
    var scope by remember { mutableStateOf(Coach.state(context, Coach.SCOPE)) }
    var own by remember {
        mutableStateOf(prefs.getString("own.values", null)?.split(",")?.map { it.toInt() })
    }
    var picked by remember { mutableStateOf<Uri?>(null) }
    var hudSize by remember { mutableIntStateOf(Hud.size(context)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picked = it }
    fun keep(values: List<Int>?) {
        own = values
        if (values == null) prefs.edit().remove("own.values").apply()
        else prefs.edit().putString("own.values", values.joinToString(",")).apply()
    }
    var liquid by remember { mutableIntStateOf(prefs.getInt("sensi.color", 0).coerceIn(0, LIQUIDS.lastIndex)) }
    val device = remember(version, ready) { SensiEngine.scan(context) }
    val allowed = remember(version) { PermissionManager.overlay(context) }
    val result = SensiEngine.generate(device, near.offset, scope.offset, own, hudSize)

    LaunchedEffect(scanning) {
        if (!scanning) return@LaunchedEffect
        step = 0
        while (step < 5) {
            delay(380)
            step++
        }
        scanning = false
        ready = true
        prefs.edit().putBoolean("sensi.done", true).apply()
    }

    picked?.let { uri -> HudSetup(uri, device) { picked = null; hudSize = Hud.size(context) } }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Section("Headshot setup") {
            val checks = listOf(
                device.model,
                String.format(java.util.Locale.US, "%.1f GB RAM · %s", device.ramGb, device.chip),
                String.format(java.util.Locale.US, "%.2f in · %d × %d", device.inches, device.width, device.height),
                "${device.maxHz} Hz screen",
                "${device.temperature} · ${device.thermal}",
            )
            if (scanning) {
                checks.take(step).forEach { Text("✓  $it") }
                LinearProgressIndicator(progress = { step / 5f }, modifier = Modifier.fillMaxWidth())
            } else {
                Text("${checks[0]} · ${device.maxHz} Hz", color = Dim)
                LiquidButton(if (ready) "Check phone again" else "Check phone and generate") { scanning = true }
            }
        }

        AnimatedVisibility(ready && !scanning, enter = fadeIn(tween(500)) + expandVertically(tween(500))) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Section("Your sensitivity") {
                    SensiEngine.NAMES.indices.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { Tile(SensiEngine.NAMES[it], result.values[it], "", Modifier.weight(1f)) }
                        }
                    }
                    Tile("Fire button size", result.fireSize, "%", Modifier.fillMaxWidth())
                    GlassButton("Copy values", Modifier.fillMaxWidth()) {
                        val text = SensiEngine.NAMES.indices.joinToString("\n") { "${SensiEngine.NAMES[it]}: ${result.values[it]}" } +
                            "\nFire button size: ${result.fireSize}%"
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Sensitivity", text))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                    }
                }

                Section("After your match") {
                    Text("Where did your drag shots go? Each answer tunes the next values.", color = Dim, fontSize = 13.sp)
                    fun answer(range: String, a: Int) {
                        Coach.report(context, range, a)
                        near = Coach.state(context, Coach.NEAR)
                        scope = Coach.state(context, Coach.SCOPE)
                        Toast.makeText(context, "Saved. Values updated.", Toast.LENGTH_SHORT).show()
                    }
                    listOf("Close range" to Coach.NEAR, "Scoped (2x, 4x)" to Coach.SCOPE).forEach { (title, range) ->
                        Text(title, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassButton("Too high", Modifier.weight(1f)) { answer(range, Coach.HIGH) }
                            GlassButton("Headshot", Modifier.weight(1f)) { answer(range, Coach.GOOD) }
                            GlassButton("Too low", Modifier.weight(1f)) { answer(range, Coach.LOW) }
                        }
                    }
                    val logged = near.matches + scope.matches
                    if (logged > 0) {
                        Text("$logged answers · ${near.headshots + scope.headshots} on target", color = Dim, fontSize = 13.sp)
                        TextButton(onClick = {
                            Coach.reset(context)
                            near = Coach.state(context, Coach.NEAR)
                            scope = Coach.state(context, Coach.SCOPE)
                        }) { Text("Forget my matches") }
                    }
                }

                Section("Start from my settings") {
                    Text("For better accuracy, copy in the values you play with now.", color = Dim, fontSize = 13.sp)
                    Toggle("Use my own values", own != null) { keep(if (it) result.values else null); if (it) {
                        Coach.reset(context)
                        near = Coach.state(context, Coach.NEAR)
                        scope = Coach.state(context, Coach.SCOPE)
                    } }
                    own?.let { values ->
                        SensiEngine.NAMES.forEachIndexed { i, name ->
                            fun change(v: Int) = keep(values.toMutableList().also { it[i] = v.coerceIn(0, 200) })
                            Text("$name: ${values[i]}", fontSize = 13.sp)
                            GlassSlider(values[i].toFloat(), { change(it.roundToInt()) }, name, range = 0f..200f)
                        }
                    }
                }

                Section("Fire button") {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LIQUIDS.forEachIndexed { i, c ->
                            Box(Modifier.size(44.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c.first, c.second)))
                                .border(if (i == liquid) 3.dp else 1.dp, if (i == liquid) Color.White else Color(0x33FFFFFF), CircleShape)
                                .clickable { liquid = i; prefs.edit().putInt("sensi.color", i).apply() })
                        }
                    }
                    Text(
                        if (hudSize > 0) "Using your measured button ($hudSize% in game)."
                        else "For the right spot and size: screenshot your Custom HUD screen, then pick it here.",
                        color = Dim, fontSize = 13.sp,
                    )
                    GlassButton(if (hudSize > 0) "Measure again" else "Pick my HUD screenshot", Modifier.fillMaxWidth()) {
                        picker.launch("image/*")
                    }
                    val colors = listOf(LIQUIDS[liquid].first, LIQUIDS[liquid].second)
                    if (!allowed) {
                        LiquidButton("Allow display over other apps", colors = colors) { PermissionManager.requestOverlay(context) }
                    } else {
                        fun guide() {
                            context.startForegroundService(
                                Intent(context, GuideService::class.java)
                                    .putExtra("right", result.fireRightMm).putExtra("bottom", result.fireBottomMm)
                                    .putExtra("size", result.fireSize)
                                    .putExtra("first", colors[0].toArgb()).putExtra("second", colors[1].toArgb()),
                            )
                        }
                        val games = listOf("com.dts.freefireth" to "Free Fire", "com.dts.freefiremax" to "Free Fire MAX")
                            .filter { context.packageManager.getLaunchIntentForPackage(it.first) != null }
                        games.forEach { (pkg, name) -> LiquidButton("Place button in $name", colors = colors) { guide(); launch(pkg) } }
                        if (games.isEmpty()) LiquidButton("Show the ring", colors = colors) { guide() }
                        TextButton(onClick = {
                            Hud.clear(context)
                            hudSize = 0
                            Toast.makeText(context, "Ring reset", Toast.LENGTH_SHORT).show()
                        }) { Text("Reset ring") }
                    }
                }

                DpiCard(version, device.width)
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: Int, unit: String, modifier: Modifier) {
    val shown by animateIntAsState(value, tween(700), label = label)
    Column(modifier.glass(RoundedCornerShape(22.dp)).padding(14.dp)) {
        Text(label, color = Dim, fontSize = 12.sp)
        Text("$shown$unit", fontSize = 30.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DpiCard(version: Int, shortSide: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var changes by remember { mutableIntStateOf(0) }
    var density by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(version, changes) { delay(300); density = withContext(Dispatchers.IO) { if (Shell.ready()) Dpi.read() else null } }
    val until = Dpi.pending(context)
    LaunchedEffect(changes) {
        while (Dpi.pending(context) > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
        delay(900)
        density = withContext(Dispatchers.IO) { if (Shell.ready()) Dpi.read() else null }
    }
    val left = (until - now).let { if (it > 0) it / 1000 + 1 else 0 }

    Section("Screen DPI") {
        val d = density
        if (d == null) {
            var hint by remember { mutableStateOf("") }
            Text("Changing DPI needs Shizuku.", color = Dim, fontSize = 13.sp)
            GlassButton("Connect Shizuku", Modifier.fillMaxWidth()) { hint = PermissionManager.connectShizuku(context) }
            if (hint.isNotEmpty()) Text(hint, color = Dim, fontSize = 13.sp)
            return@Section
        }
        val best = Dpi.recommended(shortSide, d.first)
        Metric("Now", "${d.second}")
        Metric("Suggested", "$best")
        if (left > 0) {
            LiquidButton("Keep this DPI (${left}s)") { Dpi.keep(context); changes++ }
            GlassButton("Undo", Modifier.fillMaxWidth()) { Dpi.revert(context); changes++ }
        } else {
            Text("Its effect on aim varies. It undoes itself after 15 seconds unless you keep it.", color = Dim, fontSize = 13.sp)
            if (d.second != best) LiquidButton("Try $best DPI") { Dpi.apply(context, best); scope.launch { delay(600); changes++ } }
            if (d.second != d.first) GlassButton("Back to ${d.first}", Modifier.fillMaxWidth()) { Dpi.reset(context); changes++ }
        }
    }
}
