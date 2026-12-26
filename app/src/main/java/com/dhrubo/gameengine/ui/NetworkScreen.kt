package com.dhrubo.gameengine.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.monitoring.NetworkTester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NetworkScreen() {
    val context = LocalContext.current
    val prefs = remember { Boost.prefs(context) }
    val hosts = listOf("google.com", "cloudflare.com", "garena.com")
    var picked by remember { mutableIntStateOf(0) }
    var custom by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(prefs.getString("pings", "")!!.lines().filter { it.isNotBlank() }) }
    val scope = rememberCoroutineScope()
    val tick = ticker(3000)
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section("Connection") { Text(remember(tick) { NetworkTester.connection(context) }) }
        Section("Latency test") {
            Chips(hosts, if (custom.isBlank()) picked else -1) { picked = it; custom = "" }
            OutlinedTextField(custom, { custom = it.trim() }, label = { Text("Or another host") }, singleLine = true)
            Button(enabled = !busy, onClick = {
                val host = custom.ifBlank { hosts[picked] }
                busy = true
                scope.launch {
                    val r = withContext(Dispatchers.IO) { NetworkTester.test(host) }
                    busy = false
                    result = r?.let {
                        "Average ${it.average} ms\nMin ${it.min} / max ${it.max} ms\nJitter ${it.jitter} ms\nFailed ${it.failed} of ${NetworkTester.ATTEMPTS}"
                    } ?: "Could not reach $host"
                    val time = SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date())
                    val line = "$time  $host  " + (r?.let { "${it.average} ms, ${it.failed} failed" } ?: "unreachable")
                    history = (listOf(line) + history).take(20)
                    prefs.edit().putString("pings", history.joinToString("\n")).apply()
                }
            }) { Text(if (busy) "Testing…" else "Run test") }
            if (result.isNotEmpty()) Text(result)
            Text("This times a connection to the host above. It is not your game server's ping.", color = Dim)
        }
        Section("History") {
            if (history.isEmpty()) Text("No tests yet", color = Dim)
            history.forEach { Text(it) }
            if (history.isNotEmpty()) TextButton(onClick = {
                history = emptyList()
                prefs.edit().remove("pings").apply()
            }) { Text("Clear") }
        }
    }
}
