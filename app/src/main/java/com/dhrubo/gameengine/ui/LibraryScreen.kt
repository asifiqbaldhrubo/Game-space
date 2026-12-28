package com.dhrubo.gameengine.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dhrubo.gameengine.data.*
import com.dhrubo.gameengine.monitoring.DisplayMonitor

@Composable
fun GameIcon(icon: Drawable, size: Int = 48) = AndroidView(
    factory = { ImageView(it) }, update = { it.setImageDrawable(icon) },
    modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size / 4).dp)),
)

private var cached: List<Game> = emptyList()

@Composable
fun LibraryScreen(launch: (String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { GameRepository(context) }
    // Loading icons is slow, so show the last list at once and refresh it off the main thread.
    var games by remember { mutableStateOf(cached) }
    LaunchedEffect(Unit) { games = withContext(Dispatchers.IO) { repo.games() }.also { cached = it } }
    var editing by remember { mutableStateOf<Game?>(null) }
    var adding by remember { mutableStateOf(false) }
    val float = rememberInfiniteTransition(label = "float").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "y")
    val shown = games.sortedWith(compareByDescending<Game> { it.favourite }.thenByDescending { it.lastPlayed })

    LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        itemsIndexed(shown, key = { _, g -> g.pkg }) { i, game ->
            val shape = RoundedCornerShape(30.dp)
            Column(
                Modifier.padding(top = if (i == 0) 8.dp else 0.dp).flipIn(i).tilt3d(9f).fillMaxWidth().clip(shape)
                    .glass(shape)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.graphicsLayer {
                        translationY = float.value * 6.dp.toPx()
                        rotationY = float.value * 14f
                        cameraDistance = 10f * density
                    }) { GameIcon(game.icon, 78) }
                    Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        Text(game.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(if (game.lastPlayed > 0) "Played from here" else "Ready to play", color = Dim, fontSize = 13.sp)
                    }
                    Text(
                        if (game.favourite) "★" else "☆", fontSize = 26.sp, color = Color(0xFFFFD166),
                        modifier = Modifier.clip(CircleShape).clickable {
                            repo.favourite(game.pkg, !game.favourite)
                            games = repo.games().also { cached = it }
                        }.padding(8.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LiquidButton("Play", Modifier.weight(1f), listOf(Color(0xFFFF5A3D), Color(0xFFFFB340))) { launch(game.pkg) }
                    GlassButton("Settings") { editing = game }
                }
            }
        }
        item {
            GlassButton("+  Add a game", Modifier.fillMaxWidth()) { adding = true }
            Spacer(Modifier.height(12.dp))
        }
    }

    editing?.let { game ->
        ProfileSheet(game, onRemove = {
            repo.remove(game.pkg)
            games = repo.games().also { cached = it }
            editing = null
        }) { editing = null }
    }

    if (adding) {
        val apps = remember { repo.allApps() }
        var query by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            confirmButton = { TextButton(onClick = { adding = false }) { Text("Close") } },
            title = { Text("Add app") },
            text = {
                Column {
                    OutlinedTextField(query, { query = it }, label = { Text("Search") }, singleLine = true)
                    LazyColumn(Modifier.height(320.dp)) {
                        items(apps.filter { it.second.contains(query, true) }, key = { it.first }) { app ->
                            Text(app.second, Modifier.fillMaxWidth().clickable {
                                repo.add(app.first)
                                games = repo.games().also { cached = it }
                                adding = false
                            }.padding(vertical = 12.dp))
                        }
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSheet(game: Game, onRemove: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { ProfileRepository(context) }
    var p by remember { mutableStateOf(repo.load(game.pkg)) }
    fun set(new: Profile) {
        p = new
        repo.save(game.pkg, new)
    }
    val rates = remember { listOf(0) + DisplayMonitor.rates(context) }
    val scales = listOf(60, 70, 80, 90, 100)
    ModalBottomSheet(onDismissRequest = close, containerColor = Color(0xD9141024)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(game.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Performance", color = Dim)
            Segments(listOf("Saver", "Balanced", "Boost"), p.mode) { set(p.copy(mode = it)) }
            Text("Refresh rate", color = Dim)
            Segments(rates.map { if (it == 0) "Auto" else "$it" }, rates.indexOf(p.hz)) { set(p.copy(hz = rates[it])) }
            Text("Resolution", color = Dim)
            Segments(scales.map { "$it%" }, scales.indexOf(p.scale)) { set(p.copy(scale = scales[it])) }
            Toggle("Do Not Disturb", p.dnd) { set(p.copy(dnd = it)) }
            Toggle("Close background apps", p.closeApps) { set(p.copy(closeApps = it)) }
            Toggle("Lock brightness", p.lockBrightness) { set(p.copy(lockBrightness = it)) }
            TextButton(onClick = onRemove) { Text("Remove game") }
        }
    }
}

@Composable
fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        GlassSwitch(on, change, label)
    }
