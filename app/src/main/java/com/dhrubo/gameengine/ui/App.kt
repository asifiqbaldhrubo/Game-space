package com.dhrubo.gameengine.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build as FilledBuild
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.SportsEsports
import com.dhrubo.gameengine.glass.LiquidItem
import com.dhrubo.gameengine.glass.LiquidTabBar
import com.dhrubo.gameengine.glass.glassBackdrop
import com.dhrubo.gameengine.glass.rememberGlassBackdrop
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.dhrubo.gameengine.BuildConfig
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TABS = listOf("Aim", "Games", "Tools")
private val PLACES = listOf(
    LiquidItem("Aim", Icons.Outlined.GpsFixed, Icons.Filled.GpsFixed),
    LiquidItem("Games", Icons.Outlined.SportsEsports, Icons.Filled.SportsEsports),
    LiquidItem("Tools", Icons.Outlined.Build, Icons.Filled.FilledBuild),
)
private val TOOLS = listOf("Device status", "Monitor", "Network", "Touch Lab", "Overlay", "Settings")

@Composable
fun App(version: Int, launch: (String) -> Unit, start: Int = 0) = EngineTheme {
    var tab by rememberSaveable { mutableIntStateOf(start) }
    var updateAsked by remember { mutableIntStateOf(0) }
    var opening by rememberSaveable { mutableStateOf(true) }
    var tool by rememberSaveable { mutableIntStateOf(-1) }
    val haptics = LocalHapticFeedback.current
    BackHandler(tab != 0 || tool >= 0) { if (tool >= 0) tool = -1 else tab = 0 }
    Surface(Modifier.fillMaxSize(), color = Graphite) {
        Box(Modifier.fillMaxSize()) {
            // What the glass bar bends and blurs: the background and the page.
            val backdrop = rememberGlassBackdrop()
            Box(Modifier.fillMaxSize().glassBackdrop(backdrop, Graphite)) {
            FlowBackground(Modifier.matchParentSize())
            // safeDrawing also keeps clear of the camera cutout and the keyboard.
            Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 84.dp)) {
                // Each page has a number so that the animation knows which way to slide.
                val page = if (tab == 2 && tool >= 0) 3 + tool else tab
                AnimatedContent(
                    targetState = page,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        val way = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(spring(0.85f, 320f)) { way * it / 4 } + fadeIn(tween(260)))
                            .togetherWith(slideOutHorizontally(spring(0.9f, 320f)) { -way * it / 5 } + fadeOut(tween(160)))
                    },
                    label = "page",
                ) { p ->
                    val angle by transition.animateFloat({ spring(0.8f, 260f) }, label = "turn") {
                        when (it) {
                            EnterExitState.PreEnter -> 10f
                            EnterExitState.Visible -> 0f
                            EnterExitState.PostExit -> -10f
                        }
                    }
                    Column(Modifier.fillMaxSize().graphicsLayer {
                        rotationY = angle
                        cameraDistance = 16f * density
                    }) {
                        Text(
                            if (p < 3) TABS[p] else TOOLS[p - 3], fontSize = 34.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 4.dp),
                        )
                        when (p) {
                            0 -> SensiScreen(version, launch)
                            1 -> LibraryScreen(launch)
                            2 -> ToolList({ tool = it }) { updateAsked++ }
                            3 -> DashboardScreen(version, launch) { tool = -1; tab = 1 }
                            4 -> MonitorScreen()
                            5 -> NetworkScreen()
                            6 -> TouchLabScreen()
                            7 -> OverlayScreen(version)
                            else -> SettingsScreen(version)
                        }
                    }
                }
            }
            }
            LiquidTabBar(
                PLACES, tab,
                { haptics.performHapticFeedback(HapticFeedbackType.LongPress); tab = it; tool = -1 },
                backdrop,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp).fillMaxWidth(),
            )
            AnimatedVisibility(opening, enter = EnterTransition.None, exit = fadeOut(tween(450)) + scaleOut(tween(450), targetScale = 1.15f)) {
                Intro { opening = false }
            }
            if (!opening) UpdatePrompt(version, updateAsked)
        }
    }
}

@Composable
private fun ToolList(open: (Int) -> Unit, update: () -> Unit) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
) {
    TOOLS.forEachIndexed { i, name ->
        Row(
            Modifier.flipIn(i).fillMaxWidth().glass(CircleShape).clickable { open(i) }
                .padding(horizontal = 22.dp, vertical = 18.dp),
            Arrangement.SpaceBetween,
        ) {
            Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text("›", color = Dim, fontSize = 18.sp)
        }
    }
    LiquidButton("Check for updates", onClick = update)
    Text("Version ${BuildConfig.VERSION_NAME}", color = Dim, fontSize = 13.sp)
}
