package com.dhrubo.sensitivity.ui

import android.app.ActivityManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.view.Display
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.dhrubo.sensitivity.AppViewModel
import kotlinx.coroutines.delay

@Composable
fun Device(model: AppViewModel) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2000); tick++ } }
    var pending by remember { mutableStateOf<Uri?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(model::export) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pending = it }

    Page("Device and tools") {
        key(tick) {
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
            val heat = context.getSystemService(PowerManager::class.java).currentThermalStatus
            val dm = context.resources.displayMetrics
            Glass("Read from Android now") {
                Line("Model", "${Build.MANUFACTURER} ${Build.MODEL}")
                Line("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                Line("Resolution", "${display.mode.physicalWidth} × ${display.mode.physicalHeight}")
                Line("Density", "${dm.densityDpi} dpi")
                Line("Refresh rate now", "${Math.round(display.refreshRate)} Hz")
                Line("Refresh options", display.supportedModes.map { Math.round(it.refreshRate) }.distinct().sorted().joinToString(" / ") + " Hz")
                Line("Free memory", "%.1f of %.1f GB".format(memory.availMem / 1e9, memory.totalMem / 1e9))
                Line("Thermal", listOf("Normal", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown").getOrElse(heat) { "Unknown" })
            }
        }
        Glass("You entered") {
            Line("DPI", model.state.dpi?.toString() ?: "Not entered")
            Note("Refresh rate is this app's screen, not the game's. Game FPS and touch sampling rate are unavailable to apps.")
        }
        Glass("DPI guide") {
            Note("Developer options → Smallest width (or your phone's display size setting). Write down the old number first. It changes the size of everything and does not guarantee better aim. Re-test after any change.")
        }
        Glass("Backup") {
            Note("Save a backup before uninstalling the app.")
            Wide("Export backup") { export.launch("dhrubo-sensitivity-backup.json") }
            OutlinedButton({ import.launch(arrayOf("*/*")) }) { Text("Import backup") }
        }
    }
    pending?.let { uri ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Replace all data with this backup?") },
            confirmButton = { TextButton({ model.import(uri); pending = null }) { Text("Replace") } },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } },
        )
    }
}
