package com.dhrubo.sensitivity.ui

import android.os.PowerManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dhrubo.sensitivity.AppViewModel
import com.dhrubo.sensitivity.domain.*

private val weapons = listOf("M1887", "M1014", "MAG-7", "Desert Eagle", "MP40", "UMP", "MP5", "M4A1", "AK47", "SCAR", "XM8", "Woodpecker", "SKS", "AC80")
private val ranges = listOf("10 m", "20 m", "30 m", "40 m", "50 m")

@Composable
fun Calibrate(model: AppViewModel) {
    val draft = model.state.draft
    if (draft != null) Record(model, draft) else Plan(model)
}

@Composable
private fun Plan(model: AppViewModel) {
    val s = model.state
    val e = s.experiment
    val last = s.batches.lastOrNull()?.conditions
    val start = e?.conditions ?: last
    var mode by rememberSaveable { mutableStateOf(start?.mode ?: Mode.DRAG) }
    var scope by rememberSaveable { mutableStateOf(start?.scope ?: Param.GENERAL) }
    var weapon by rememberSaveable { mutableStateOf(start?.weapon ?: "M1887") }
    var range by rememberSaveable { mutableStateOf(start?.range ?: "10 m") }
    var moving by rememberSaveable { mutableStateOf(start?.moving ?: false) }
    var size by rememberSaveable { mutableIntStateOf(20) }
    val heat = LocalContext.current.getSystemService(PowerManager::class.java).currentThermalStatus
    var dips by rememberSaveable { mutableStateOf(false) }
    // During a test the conditions are locked so old and new values stay comparable.
    val c = e?.conditions ?: Conditions(mode, scope, weapon, range, moving)

    Page("Calibrate") {
        if (e != null) Glass("Test running: ${e.param.label} ${e.from} → ${e.to}") {
            Text("Set ${e.param.label} to ${e.to} in the game.")
            Note(e.reason)
            Note("Conditions are locked: ${c.describe()}")
            val verdict = Optimizer.judge(s, e)
            Text(verdict.text)
            Wide("Keep new value", verdict.ready) { model.decide(true) }
            OutlinedButton({ model.decide(false) }, Modifier.fillMaxWidth()) { Text("Reject, go back to ${e.from}") }
        } else {
            Glass("Shot type") { Chips(Mode.entries, mode, { it.label }) { mode = it; if (it != Mode.SCOPED) scope = Param.GENERAL else scope = Param.RED_DOT } }
            if (mode == Mode.SCOPED) Glass("Scope") {
                Chips(listOf(Param.RED_DOT, Param.X2, Param.X4, Param.SNIPER), scope, { it.label }) { scope = it }
            }
            Glass("Weapon") { Chips(weapons, weapon, { it }) { weapon = it } }
            Glass("Range and target") {
                Chips(ranges, range, { it }) { range = it }
                Chips(listOf(false, true), moving, { if (it) "Moving" else "Standing" }) { moving = it }
            }
        }
        Glass("Batch") {
            Chips(listOf(10, 20, 30, 50), size, { "$it shots" }) { size = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(dips, { dips = it })
                Text("Lag, FPS drops or a hot phone")
            }
            if (heat >= PowerManager.THERMAL_STATUS_MODERATE) Note("Android reports the phone is heating up, so this batch will be marked unsteady.")
            Wide("Start batch") { model.startBatch(c, size, dips || heat >= PowerManager.THERMAL_STATUS_MODERATE) }
        }
        if (e == null) Advisor(model, c)
    }
}

@Composable
private fun Advisor(model: AppViewModel, c: Conditions) {
    val s = model.state
    val m = Metrics.of(Metrics.comparable(s, s.activeId, c))
    Glass("Suggestion for these conditions") {
        when (val a = Optimizer.advise(s, c)) {
            is Advice.Wait -> Text(a.why)
            is Advice.Change -> {
                Text("${a.param.label}: ${a.from} → ${a.to} (${"%+d".format(a.to - a.from)})")
                Note(a.reason)
                Note("Evidence: ${m.valid} shots in ${m.batches} batches, ${m.confidence} confidence. To test: record 2 batches of 20 with the new value, same conditions.")
                Wide("Start this test") { model.startExperiment(a.param, a.to, c, a.reason) }
            }
        }
    }
    var param by rememberSaveable { mutableStateOf(Param.FIRE_BUTTON) }
    var value by rememberSaveable { mutableStateOf("") }
    Glass("Test a value of your own") {
        Chips(Param.entries, param, { it.label }) { param = it; value = "" }
        Number("New value (now ${s.active?.values?.get(param)})", value) { value = it }
        Wide("Start my test", value.toIntOrNull()?.let { it in 0..param.max } == true) {
            model.startExperiment(param, value.toInt(), c, "Your own test.")
        }
    }
}

@Composable
private fun Record(model: AppViewModel, d: Batch) {
    val full = d.shots.size >= d.size
    @Composable
    fun RowScope.Hit(o: Outcome, color: Color) = Button(
        { model.shot(o) }, Modifier.weight(1f).height(72.dp), enabled = !full,
        colors = ButtonDefaults.buttonColors(containerColor = color), contentPadding = PaddingValues(4.dp),
    ) { Text("${o.label}\n${d.shots.count { it == o }}", textAlign = androidx.compose.ui.text.style.TextAlign.Center) }

    val gap = Arrangement.spacedBy(8.dp)
    val miss = Color(0xFF3B3470)
    Page("Shot ${d.shots.size} of ${d.size}") {
        Note(d.conditions.describe())
        Note("Start on the upper chest. After each shot, tap where it went.")
        Row(horizontalArrangement = gap) { Hit(Outcome.ABOVE, miss) }
        Row(horizontalArrangement = gap) {
            Hit(Outcome.LEFT, miss); Hit(Outcome.HEAD, Color(0xFFD9534F)); Hit(Outcome.RIGHT, miss)
        }
        Row(horizontalArrangement = gap) { Hit(Outcome.BODY, Color(0xFF2F7E8F)) }
        Row(horizontalArrangement = gap) { Hit(Outcome.BELOW, miss) }
        Row(horizontalArrangement = gap) { Hit(Outcome.UNCERTAIN, Color(0xFF555566)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(d.unstable, { model.markUnstable(it) })
            Text("Lag or FPS drops happened")
        }
        OutlinedButton({ model.undo() }, Modifier.fillMaxWidth(), enabled = d.shots.isNotEmpty()) { Text("Undo last shot") }
        Wide(if (full) "Save batch" else "Save early", d.shots.isNotEmpty()) { model.finishBatch() }
        TextButton({ model.discardBatch() }) { Text("Discard batch") }
    }
}
