package com.dhrubo.sensitivity.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.dhrubo.sensitivity.AppViewModel

enum class Tab(val label: String, val icon: String) {
    DASHBOARD("Dashboard", "◉"), CALIBRATE("Calibrate", "⌖"), PROFILES("Profiles", "≡"), HISTORY("History", "↺")
}

@Composable
fun App(model: AppViewModel) = MaterialTheme(
    colorScheme = darkColorScheme(primary = Accent, onPrimary = Color.White, secondaryContainer = Color(0xFF3B3470)),
) {
    var tab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
    // "setup" edits values, "device" shows diagnostics and backup.
    var sub by rememberSaveable { mutableStateOf("") }
    val needsSetup = !model.state.confirmed
    BackHandler(sub.isNotEmpty() || tab != Tab.DASHBOARD) { if (sub.isNotEmpty()) sub = "" else tab = Tab.DASHBOARD }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF231A55), Color(0xFF10202F), Color(0xFF2B1420))))) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            bottomBar = {
                if (!needsSetup) NavigationBar(containerColor = Color(0x33000000)) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t; sub = "" },
                            icon = { Text(t.icon, style = MaterialTheme.typography.titleLarge) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding()) {
                when {
                    needsSetup || sub == "setup" -> Setup(model) { sub = "" }
                    sub == "device" -> Device(model)
                    else -> key(tab) {
                        when (tab) {
                            Tab.DASHBOARD -> Dashboard(model, { tab = Tab.CALIBRATE }, { sub = it })
                            Tab.CALIBRATE -> Calibrate(model)
                            Tab.PROFILES -> Profiles(model) { sub = "setup" }
                            Tab.HISTORY -> History(model)
                        }
                    }
                }
            }
        }
    }
}
