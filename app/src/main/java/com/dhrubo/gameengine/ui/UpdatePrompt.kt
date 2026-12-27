package com.dhrubo.gameengine.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dhrubo.gameengine.update.Release
import com.dhrubo.gameengine.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Looks for a release each time the app comes forward; [request] forces a check and reports the answer. */
@Composable
fun UpdatePrompt(version: Int, request: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<Release?>(null) }
    var later by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf<Float?>(null) }
    var checkedAt by remember { mutableLongStateOf(0L) }
    var seen by remember { mutableIntStateOf(request) }

    LaunchedEffect(version, request) {
        val asked = request != seen
        seen = request
        if (!asked && System.currentTimeMillis() - checkedAt < 10 * 60_000) return@LaunchedEffect
        val found = withContext(Dispatchers.IO) { runCatching { Updater.check() } }
        if (found.isSuccess) checkedAt = System.currentTimeMillis()
        if (asked) {
            later = ""
            if (found.isFailure) Toast.makeText(context, "Couldn't reach GitHub", Toast.LENGTH_SHORT).show()
            else if (found.getOrNull() == null) Toast.makeText(context, "You have the latest version", Toast.LENGTH_SHORT).show()
        }
        found.getOrNull()?.let { release = it }
    }

    val r = release ?: return
    if (r.version == later) return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Update ${r.version} is ready") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(r.notes.ifBlank { "A new version is available." }, color = Dim)
                progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            Button(enabled = progress == null, onClick = {
                if (!Updater.allowed(context)) {
                    Toast.makeText(context, "Allow installs, come back and tap Update again", Toast.LENGTH_LONG).show()
                    Updater.askPermission(context)
                } else {
                    progress = 0f
                    scope.launch {
                        val done = withContext(Dispatchers.IO) {
                            runCatching {
                                val app = context.applicationContext
                                Updater.install(app, Updater.download(app, r) { progress = it })
                            }
                        }
                        progress = null
                        if (done.isFailure) Toast.makeText(context, "Update failed. Try again.", Toast.LENGTH_LONG).show()
                    }
                }
            }) { Text("Update") }
        },
        dismissButton = { TextButton(enabled = progress == null, onClick = { later = r.version }) { Text("Later") } },
    )
}
