package com.dhrubo.gameengine.ui

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.engine.Shell
import com.dhrubo.gameengine.monitoring.DisplayMonitor
import com.dhrubo.gameengine.overlay.OverlayService
import com.dhrubo.gameengine.permissions.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val COMMANDS = listOf(
    "cmd game mode performance|standard|battery <game>" to "Android's game mode for one game",
    "cmd game set --downscale 0.8 <game>" to "Lower render resolution. Undo: cmd game reset <game>",
    "settings put system peak_refresh_rate / min_refresh_rate" to "Preferred screen refresh rate",
    "settings put global vivo_screen_refresh_rate_mode" to "vivo's refresh rate setting",
    "cmd notification set_dnd priority|off" to "Do Not Disturb",
    "cmd display set-brightness 0..1" to "Screen brightness",
    "settings put system accelerometer_rotation 0|1" to "Rotation lock",
    "am kill-all" to "Closes background processes",
)

@Composable
fun SettingsScreen(version: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section("Permissions") {
            Metric("Floating panel", if (remember(version) { PermissionManager.overlay(context) }) "Allowed" else "Not allowed")
            Button(onClick = { PermissionManager.requestOverlay(context) }) { Text("Overlay settings") }
            Metric("Shizuku", if (remember(version) { PermissionManager.shizukuReady() }) "Connected" else "Not connected")
            Button(onClick = { hint = PermissionManager.connectShizuku(context) }) { Text("Connect Shizuku") }
            if (hint.isNotEmpty()) Text(hint, color = Dim)
        }
        Section("Profiles") {
            Text("Settings changed for a game are put back when you exit game mode.", color = Dim)
            OutlinedButton(onClick = {
                context.stopService(Intent(context, OverlayService::class.java))
                Shell.BG.execute { Boost.restore(context.applicationContext) }
                hint = if (Shell.ready()) "Restoring" else "Connect Shizuku to restore settings"
            }) { Text("Stop and restore settings") }
        }
        Section("ADB guide: what Shizuku changes") {
            COMMANDS.forEach { (command, meaning) ->
                SelectionContainer { Text(command, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
                Text(meaning, color = Dim)
            }
        }
        Section("Privacy") {
            Text("Your profiles, notes and history stay on this phone. The app uses the internet only when you run a latency test.", color = Dim)
        }
        Section("Diagnostics") {
            Button(onClick = {
                scope.launch {
                    report = withContext(Dispatchers.IO) {
                        "Phone: ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n" +
                            "Shizuku: ${Shell.ready()}  Shell: ${Shell.run("id -un")}\n" +
                            "Modes: ${DisplayMonitor.rates(context)}\n" +
                            "Last error: ${Shell.lastError}\n" +
                            Shell.run("for t in system global secure; do settings list \$t | grep -i -e refresh -e fps | sed \"s/^/\$t: /\"; done")
                    }
                }
            }) { Text("Run report") }
            if (report.isNotEmpty()) SelectionContainer { Text(report, fontSize = 12.sp) }
        }
    }
}
