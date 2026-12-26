package com.dhrubo.gameengine.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.permissions.PermissionManager
import com.dhrubo.gameengine.recording.RecordActivity
import com.dhrubo.gameengine.recording.RecordService

@Composable
fun OverlayScreen(version: Int) {
    val context = LocalContext.current
    val allowed = remember(version) { PermissionManager.overlay(context) }
    var mic by remember { mutableStateOf(Boost.prefs(context).getBoolean("mic", false)) }
    var notes by remember { mutableStateOf(Boost.prefs(context).getString("notes", "")!!) }
    val tick = ticker(1000)
    val recording = remember(tick, version) { RecordService.active }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section("Floating panel") {
            Text("Lets the panel appear over your game. Tap the small edge bar in game to open it.", color = Dim)
            Metric("Permission", if (allowed) "Allowed" else "Not allowed")
            if (!allowed) Button(onClick = { PermissionManager.requestOverlay(context) }) { Text("Allow floating panel") }
        }
        Section("Screen recording") {
            Text("Android asks for your consent each time. Videos go to Movies/DhruboEngine.", color = Dim)
            Toggle("Record microphone", mic) {
                mic = it
                Boost.prefs(context).edit().putBoolean("mic", it).apply()
            }
            Button(onClick = {
                if (recording) context.stopService(Intent(context, RecordService::class.java))
                else context.startActivity(Intent(context, RecordActivity::class.java))
            }) { Text(if (recording) "Stop recording" else "Start recording") }
        }
        Section("Session notes") {
            OutlinedTextField(notes, {
                notes = it
                Boost.prefs(context).edit().putString("notes", it).apply()
            }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        }
    }
}
