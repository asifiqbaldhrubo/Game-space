package com.dhrubo.gameengine.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PAGES = listOf("Home", "Sensi", "Library", "Monitor", "Network", "Touch Lab", "Overlay", "Settings")

@Composable
fun App(version: Int, launch: (String) -> Unit) = EngineTheme {
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(page != 0) { page = 0 }
    Surface(Modifier.fillMaxSize(), color = Graphite) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(Color(0xFF14224A), Color(0xFF07080F), Color(0xFF2A1440))),
            ),
        ) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Text(
                    if (page == 0) "Game Engine" else PAGES[page], fontSize = 34.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 2.dp),
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (page) {
                        0 -> DashboardScreen(version, launch) { page = 2 }
                        1 -> SensiScreen(version, launch)
                        2 -> LibraryScreen(launch)
                        3 -> MonitorScreen()
                        4 -> NetworkScreen()
                        5 -> TouchLabScreen()
                        6 -> OverlayScreen(version)
                        else -> SettingsScreen(version)
                    }
                }
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().clip(CircleShape)
                        .background(Color(0x26FFFFFF)).border(1.dp, Color(0x40FFFFFF), CircleShape)
                        .horizontalScroll(rememberScrollState()).padding(5.dp),
                ) {
                    PAGES.forEachIndexed { i, name ->
                        Text(
                            name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            color = if (page == i) Color.White else Dim,
                            modifier = Modifier.clip(CircleShape)
                                .background(if (page == i) Cyan else Color.Transparent)
                                .clickable { page = i }.padding(horizontal = 16.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        }
    }
}
