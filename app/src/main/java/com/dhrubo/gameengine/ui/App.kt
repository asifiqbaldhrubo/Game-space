package com.dhrubo.gameengine.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PAGES = listOf("Home", "Library", "Monitor", "Network", "Touch Lab", "Overlay", "Settings")

@Composable
fun App(version: Int, launch: (String) -> Unit) = EngineTheme {
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(page != 0) { page = 0 }
    Surface(Modifier.fillMaxSize(), color = Graphite) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
            Text(
                "DHRUBO GAME ENGINE", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Black,
                letterSpacing = 2.sp, modifier = Modifier.padding(16.dp),
            )
            ScrollableTabRow(selectedTabIndex = page, edgePadding = 8.dp, containerColor = Graphite) {
                PAGES.forEachIndexed { i, name ->
                    Tab(selected = page == i, onClick = { page = i }, text = { Text(name) })
                }
            }
            Box(Modifier.fillMaxSize()) {
                when (page) {
                    0 -> DashboardScreen(version, launch) { page = 1 }
                    1 -> LibraryScreen(launch)
                    2 -> MonitorScreen()
                    3 -> NetworkScreen()
                    4 -> TouchLabScreen()
                    5 -> OverlayScreen(version)
                    else -> SettingsScreen(version)
                }
            }
        }
    }
}
