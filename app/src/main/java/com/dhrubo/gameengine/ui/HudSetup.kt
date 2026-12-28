package com.dhrubo.gameengine.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dhrubo.gameengine.sensi.Device
import com.dhrubo.gameengine.sensi.Hud
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Full-screen marking of the fire button. The screenshot is shown turned, so hold the phone sideways. */
@Composable
fun HudSetup(uri: Uri, device: Device, close: () -> Unit) {
    val context = LocalContext.current
    var image by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        val loaded = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
        if (loaded == null || !Hud.matches(device, loaded.width, loaded.height)) {
            Toast.makeText(context, "Pick a full, uncropped landscape screenshot from this phone", Toast.LENGTH_LONG).show()
            close()
        } else image = loaded
    }
    val original = image ?: return
    val turned = remember(original) {
        Bitmap.createBitmap(original, 0, 0, original.width, original.height, Matrix().apply { postRotate(90f) }, true)
    }
    // Position and size in screenshot pixels, starting where the button usually is.
    var x by remember { mutableFloatStateOf(original.width * 0.82f) }
    var y by remember { mutableFloatStateOf(original.height * 0.68f) }
    var d by remember { mutableFloatStateOf(original.height * 0.17f) }
    var hud by remember { mutableIntStateOf(Hud.size(context).takeIf { it > 0 } ?: 50) }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF07060F)).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Turn your phone sideways. Drag the ring onto your fire button.", color = Dim, fontSize = 13.sp)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val density = LocalDensity.current
                val scale = with(density) { minOf(maxWidth.toPx() / turned.width, maxHeight.toPx() / turned.height) }
                val wide = with(density) { (turned.width * scale).toDp() }
                val tall = with(density) { (turned.height * scale).toDp() }
                Box(Modifier.size(wide, tall).pointerInput(scale) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        // Turned clockwise: screen down is image right, screen left is image down.
                        x = (x + drag.y / scale).coerceIn(0f, original.width.toFloat())
                        y = (y - drag.x / scale).coerceIn(0f, original.height.toFloat())
                    }
                }) {
                    Image(turned.asImageBitmap(), "Your Custom HUD", Modifier.fillMaxSize())
                    Canvas(Modifier.fillMaxSize()) {
                        val centre = Offset((original.height - y) * scale, x * scale)
                        drawCircle(Aqua.copy(alpha = 0.3f), d * scale / 2, centre)
                        drawCircle(Aqua, d * scale / 2, centre, style = Stroke(2.dp.toPx()))
                        drawCircle(Color.White, 2.dp.toPx(), centre)
                    }
                }
            }
            Text("Ring size: match the button's edge", color = Dim, fontSize = 12.sp)
            GlassSlider(d, { d = it }, "Ring size", range = original.height * 0.05f..original.height * 0.4f)
            Text("Size the game shows for this button: $hud%", fontSize = 13.sp)
            GlassSlider(hud.toFloat(), { hud = it.roundToInt() }, "Button size", range = 20f..100f)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Cancel", Modifier.weight(1f), close)
                GlassButton("Save my button", Modifier.weight(1f)) {
                    Hud.save(context, device, original.width, original.height, x, y, d, hud)
                    Toast.makeText(context, "Fire button saved", Toast.LENGTH_SHORT).show()
                    close()
                }
            }
        }
    }
}
