package com.dhrubo.gameengine.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dhrubo.gameengine.monitoring.*
import com.dhrubo.gameengine.permissions.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun MonitorScreen() {
    val context = LocalContext.current
    val tick = ticker()
    var load by remember { mutableStateOf<Float?>(null) }
    var clocks by remember { mutableStateOf(emptyList<Int>()) }
    LaunchedEffect(Unit) {
        val cpu = CpuMonitor()
        while (true) {
            withContext(Dispatchers.IO) { cpu.load() to cpu.clocks() }.let { load = it.first; clocks = it.second }
            delay(1500)
        }
    }
    val memory = remember(tick) { MemoryMonitor.read(context) }
    val battery = remember(tick) { BatteryMonitor.read(context) }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section("Processor") {
            Metric("CPU load", load?.let { "${(it * 100).toInt()}%" } ?: if (PermissionManager.shizukuReady()) "Reading…" else "Needs Shizuku", load)
            if (clocks.isEmpty()) Metric("Core clocks", "Unavailable")
            clocks.forEachIndexed { i, mhz -> Metric("Core $i", "$mhz MHz") }
            Metric("GPU", "Not exposed to apps")
        }
        Section("Memory") {
            Metric("Used", "${memory.usedMb} MB", memory.fraction)
            Metric("Total", "${memory.totalMb} MB")
        }
        Section("Battery and thermal") {
            Metric("Level", "${battery.level}%", battery.level / 100f)
            Metric("Temperature", "${battery.temperature}°C")
            Metric("Voltage", "${battery.volts} V")
            Metric("Charging", if (battery.charging) "Yes" else "No")
            Metric("Thermal status", remember(tick) { ThermalMonitor.status(context) })
        }
        Section("Display") {
            Metric("Refresh rate now", "${remember(tick) { DisplayMonitor.hz(context) }} Hz")
            Metric("Supported", DisplayMonitor.rates(context).joinToString() + " Hz")
            Metric("Resolution", DisplayMonitor.resolution(context))
        }
        Text("Game FPS is shown in the in-game panel when Shizuku is connected.", color = Dim)
    }
}
