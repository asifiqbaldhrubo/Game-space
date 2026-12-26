package com.dhrubo.gameengine.ui

import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.dhrubo.gameengine.data.*
import com.dhrubo.gameengine.monitoring.DisplayMonitor

@Composable
fun GameIcon(icon: Drawable) = AndroidView(
    factory = { ImageView(it) }, update = { it.setImageDrawable(icon) }, modifier = Modifier.size(48.dp),
)

@Composable
fun Chips(labels: List<String>, selected: Int, pick: (Int) -> Unit) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            FilterChip(selected = i == selected, onClick = { pick(i) }, label = { Text(label) })
        }
    }
}

@Composable
fun LibraryScreen(launch: (String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { GameRepository(context) }
    var games by remember { mutableStateOf(repo.games()) }
    var search by remember { mutableStateOf("") }
    var category by remember { mutableIntStateOf(0) }
    var sort by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Game?>(null) }
    var adding by remember { mutableStateOf(false) }

    val shown = games
        .filter { it.name.contains(search, true) && (category == 0 || it.favourite) }
        .let { list -> if (sort == 1) list.sortedByDescending { it.lastPlayed } else list }

    LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(
                search, { search = it }, label = { Text("Search games") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Chips(listOf("All games", "Favourites"), category) { category = it }
            Chips(listOf("Sort by name", "Recently played"), sort) { sort = it }
            Button(onClick = { adding = true }) { Text("Add app") }
        }
        items(shown, key = { it.pkg }) { game ->
            Section(if (game.favourite) "Favourite" else "Game") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GameIcon(game.icon)
                    Text(game.name, Modifier.weight(1f).padding(horizontal = 12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { launch(game.pkg) }) { Text("Play") }
                    OutlinedButton(onClick = { editing = game }) { Text("Profile") }
                    TextButton(onClick = {
                        repo.favourite(game.pkg, !game.favourite)
                        games = repo.games()
                    }) { Text(if (game.favourite) "★" else "☆") }
                }
            }
        }
    }

    editing?.let { game ->
        ProfileDialog(game, onRemove = {
            repo.remove(game.pkg)
            games = repo.games()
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
                                games = repo.games()
                                adding = false
                            }.padding(vertical = 12.dp))
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ProfileDialog(game: Game, onRemove: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { ProfileRepository(context) }
    var p by remember { mutableStateOf(repo.load(game.pkg)) }
    fun set(new: Profile) {
        p = new
        repo.save(game.pkg, new)
    }
    val rates = remember { listOf(0) + DisplayMonitor.rates(context) }
    val scales = listOf(60, 70, 80, 90, 100)
    AlertDialog(
        onDismissRequest = close,
        confirmButton = { Button(onClick = close) { Text("Done") } },
        dismissButton = { TextButton(onClick = onRemove) { Text("Remove game") } },
        title = { Text(game.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Performance", color = Dim)
                Chips(listOf("Saver", "Balanced", "Boost"), p.mode) { set(p.copy(mode = it)) }
                Text("Refresh rate", color = Dim)
                Chips(rates.map { if (it == 0) "Auto" else "$it Hz" }, rates.indexOf(p.hz)) { set(p.copy(hz = rates[it])) }
                Text("Resolution", color = Dim)
                Chips(scales.map { "$it%" }, scales.indexOf(p.scale)) { set(p.copy(scale = scales[it])) }
                Toggle("Do Not Disturb", p.dnd) { set(p.copy(dnd = it)) }
                Toggle("Close background apps", p.closeApps) { set(p.copy(closeApps = it)) }
                Toggle("Lock brightness", p.lockBrightness) { set(p.copy(lockBrightness = it)) }
            }
        },
    )
}

@Composable
fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, change)
    }
