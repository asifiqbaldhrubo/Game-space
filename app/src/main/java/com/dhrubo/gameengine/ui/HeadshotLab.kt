package com.dhrubo.gameengine.ui

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhrubo.gameengine.R
import com.dhrubo.gameengine.engine.Boost
import com.dhrubo.gameengine.sensi.Coach

private data class Drill(
    val name: String, val range: String, val guns: String, val distance: String, val steps: List<String>,
)

private val DRILLS = listOf(
    Drill("Drag", Coach.NEAR, "SMG, shotgun", "Close", listOf(
        "Rest the crosshair on the upper chest.", "Press fire and swipe up once.", "Stop the swipe at the head, don't flick past it.")),
    Drill("One tap", Coach.NEAR, "Desert Eagle, Woodpecker", "Close to mid", listOf(
        "Stop moving for a moment.", "Tap fire once with a short upward drag.", "Let the gun settle before the next tap.")),
    Drill("Scoped", Coach.SCOPE, "AR with a scope", "Mid to long", listOf(
        "Open the scope on the neck.", "Fire short bursts.", "Pull down gently to hold the head.")),
)

private val ZONES = listOf("Head", "Body", "Over", "Side")
private val HeadRed = Color(0xFFFF453A)
private val Good = Color(0xFF30D158)
private val Warm = Color(0xFFFFB340)

/** Where the head and the upper chest sit on the avatar picture, as fractions of its size. */
private const val HEAD_LEFT = 0.35f
private const val HEAD_RIGHT = 0.62f
private const val HEAD_BOTTOM = 0.165f
private const val CHEST_Y = 0.27f
private const val HEAD_X = 0.48f

private fun count(c: Context, drill: String, zone: String) = Boost.prefs(c).getInt("lab.$drill.$zone", 0)

private fun add(c: Context, drill: String, zone: String) =
    Boost.prefs(c).edit().putInt("lab.$drill.$zone", count(c, drill, zone) + 1).apply()

private fun clear(c: Context) {
    val p = Boost.prefs(c)
    p.edit().also { e -> p.all.keys.filter { it.startsWith("lab.") }.forEach { e.remove(it) } }.apply()
}

/** The player taps where the shots landed; high and low tune the sensitivity. */
@Composable
fun HeadshotLab(report: (String, Int) -> Unit, forget: () -> Unit) {
    val context = LocalContext.current
    var picked by rememberSaveable { mutableIntStateOf(0) }
    var advice by rememberSaveable { mutableStateOf("") }
    var changed by remember { mutableIntStateOf(0) }
    // The last shots tapped, as fractions of the picture, newest last.
    var shots by remember(picked) { mutableStateOf(listOf<Pair<Offset, Color>>()) }
    val drill = DRILLS[picked]
    val tally = remember(picked, changed) { ZONES.map { count(context, drill.name, it) } }

    Row(
        Modifier.fillMaxWidth().glass(CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DRILLS.forEachIndexed { i, d ->
            Box(
                Modifier.weight(1f).height(40.dp).clip(CircleShape)
                    .background(if (i == picked) Violet else Color.Transparent)
                    .clickable { picked = i; advice = "" },
                contentAlignment = Alignment.Center,
            ) { Text(d.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
    }

    Metric("Guns", drill.guns)
    Metric("Distance", drill.distance)
    drill.steps.forEachIndexed { i, step -> Text("${i + 1}.  $step", fontSize = 13.sp) }
    Text("Try 10 shots in the training ground, then tap where most landed.", color = Dim, fontSize = 13.sp)

    val avatar = androidx.compose.ui.graphics.ImageBitmap.imageResource(R.drawable.avatar)
    val motion = rememberInfiniteTransition(label = "aim")
    val swipe by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing)), label = "swipe")
    val pulse by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(240.dp, 420.dp).pointerInput(picked) {
            detectTapGestures { at ->
                // The picture sits below a strip for shots that went over the head.
                val tall = size.height * 0.88f
                val wide = tall * avatar.width / avatar.height
                val x = (at.x - (size.width - wide) / 2) / wide
                val y = (at.y - size.height * 0.1f) / tall
                val zone: Int
                val color: Color
                when {
                    y < 0f -> { zone = 2; color = Warm; report(drill.range, Coach.HIGH); advice = "Over the head: sensitivity lowered. Shorten the drag a little." }
                    y < HEAD_BOTTOM && x in HEAD_LEFT..HEAD_RIGHT -> { zone = 0; color = Good; report(drill.range, Coach.GOOD); advice = "Headshot. Keep this setting." }
                    y < HEAD_BOTTOM || x < 0.05f || x > 0.95f -> {
                        zone = 3; color = Warm
                        advice = "${if (x < HEAD_X) "Left" else "Right"} of the target: line up ${if (x < HEAD_X) "further right" else "further left"} before firing. Sensitivity unchanged."
                    }
                    else -> { zone = 1; color = Aqua; report(drill.range, Coach.LOW); advice = "Body hit: sensitivity raised. Carry the drag higher." }
                }
                shots = (shots + (Offset(x, y) to color)).takeLast(10)
                add(context, drill.name, ZONES[zone])
                changed++
            }
        }) {
            val tall = size.height * 0.88f
            val wide = tall * avatar.width / avatar.height
            val left = (size.width - wide) / 2
            val top = size.height * 0.1f
            fun at(x: Float, y: Float) = Offset(left + x * wide, top + y * tall)

            // Floor glow under the feet.
            scale(1f, 0.18f, at(0.5f, 0.99f)) {
                drawCircle(Brush.radialGradient(listOf(Violet.copy(alpha = 0.7f), Color.Transparent), at(0.5f, 0.99f), wide * 0.7f), wide * 0.7f, at(0.5f, 0.99f))
            }
            translate(left, top) {
                drawImage(avatar, dstSize = IntSize(wide.toInt(), tall.toInt()))
            }

            // The "over the head" line.
            drawLine(Dim.copy(alpha = 0.45f), Offset(0f, top - 4.dp.toPx()), Offset(size.width, top - 4.dp.toPx()), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)))

            // Lock-on corners round the head.
            val a = at(HEAD_LEFT, 0f)
            val b = at(HEAD_RIGHT, HEAD_BOTTOM)
            val grow = pulse * 3.dp.toPx()
            val arm = 10.dp.toPx()
            listOf(
                Triple(a.x - grow, a.y - grow, 1f to 1f), Triple(b.x + grow, a.y - grow, -1f to 1f),
                Triple(a.x - grow, b.y + grow, 1f to -1f), Triple(b.x + grow, b.y + grow, -1f to -1f),
            ).forEach { (x, y, d) ->
                drawLine(HeadRed, Offset(x, y), Offset(x + arm * d.first, y), 3.dp.toPx(), StrokeCap.Round)
                drawLine(HeadRed, Offset(x, y), Offset(x, y + arm * d.second), 3.dp.toPx(), StrokeCap.Round)
            }

            // Where to start, and for a drag the path the thumb follows.
            val start = at(HEAD_X, if (drill.name == "Scoped") HEAD_BOTTOM else CHEST_Y)
            val end = at(HEAD_X, HEAD_BOTTOM * 0.55f)
            drawCircle(Color.White, 7.dp.toPx(), start, style = Stroke(1.5.dp.toPx()))
            drawCircle(Color.White, 2.dp.toPx(), start)
            if (drill.name != "Scoped") {
                val tip = start + (end - start) * swipe
                drawLine(Brush.verticalGradient(listOf(Color.White, Color.Transparent), tip.y, start.y + 1f), start, tip, 3.dp.toPx(), StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = 1f - swipe * 0.6f), 4.dp.toPx(), tip)
            }

            shots.forEach { (p, color) ->
                val c = at(p.x, p.y)
                drawCircle(color.copy(alpha = 0.35f), 9.dp.toPx(), c)
                drawCircle(color, 4.dp.toPx(), c)
            }
        }
    }
    Text("Above the line = over · red corners = head · tap beside the character for a miss", color = Dim, fontSize = 12.sp)
    if (advice.isNotEmpty()) Text(advice, fontWeight = FontWeight.SemiBold)

    val total = tally.sum()
    if (total > 0) {
        Metric("${drill.name}: headshot rate", "${tally[0] * 100 / total}% of $total", tally[0].toFloat() / total)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            ZONES.forEachIndexed { i, zone ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${tally[i]}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(zone, color = Dim, fontSize = 12.sp)
                }
            }
        }
        TextButton(onClick = { clear(context); shots = emptyList(); advice = ""; changed++; forget() }) { Text("Forget my matches") }
    }
}
