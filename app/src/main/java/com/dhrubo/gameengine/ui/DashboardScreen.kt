package com.dhrubo.gameengine.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dhrubo.gameengine.data.GameRepository
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.monitoring.*
import com.dhrubo.gameengine.permissions.PermissionManager

@Composable
fun DashboardScreen(version: Int, launch: (String) -> Unit, library: () -> Unit) {
    val context = LocalContext.current
    val tick = ticker()
    val memory = remember(tick) { MemoryMonitor.read(context) }
    val battery = remember(tick) { BatteryMonitor.read(context) }
    val games = remember(version) { GameRepository(context).games() }
    val recent = games.sortedByDescending { it.lastPlayed }.take(4)
    val connected = remember(version, tick) { PermissionManager.shizukuReady() }
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section("Device status") {
            Metric("Memory", "${memory.usedMb} / ${memory.totalMb} MB", memory.fraction)
            Metric("Battery", "${battery.level}%  ${battery.temperature}°C", battery.level / 100f)
            Metric("Thermal", remember(tick) { ThermalMonitor.status(context) })
            Metric("Screen", "${remember(tick) { DisplayMonitor.hz(context) }} Hz")
            Metric("Shizuku", if (connected) "Connected" else "Not connected")
            if (!connected) {
                var hint by remember { mutableStateOf("") }
                Button(onClick = { hint = PermissionManager.connectShizuku(context) }) { Text("Connect Shizuku") }
                if (hint.isNotEmpty()) Text(hint, color = Dim)
            }
        }
        Section("Quick launch") {
            if (recent.isEmpty()) Text("No games yet. Add one in the Library.", color = Dim)
            recent.forEach { game ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    GameIcon(game.icon)
                    Text(game.name, Modifier.weight(1f).padding(horizontal = 12.dp))
                    Button(onClick = { launch(game.pkg) }) { Text("Play") }
                }
            }
            TextButton(onClick = library) { Text("Open Library") }
        }
        val last = Boost.prefs(context).getString("last_pkg", null)
        if (last != null) {
            Section("Last session") {
                Metric("Game", games.firstOrNull { it.pkg == last }?.name ?: last)
                Metric("Length", "${Boost.prefs(context).getLong("last_ms", 0) / 60000} min")
            }
        }
    }
}
