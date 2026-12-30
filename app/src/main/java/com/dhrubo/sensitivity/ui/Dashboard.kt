package com.dhrubo.sensitivity.ui

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.dhrubo.sensitivity.AppViewModel
import com.dhrubo.sensitivity.domain.*

@Composable
fun Dashboard(model: AppViewModel, calibrate: () -> Unit, open: (String) -> Unit) {
    val s = model.state
    val values = s.version(s.playingId)?.values ?: return
    Page("Sensitivity Engine") {
        Glass(if (s.experiment != null) "Testing these values now" else "Active values") {
            Param.entries.forEach { Line(it.label, values.getValue(it).toString()) }
        }
        val last = s.batches.lastOrNull()
        Glass("Next step") {
            Text(
                when {
                    s.draft != null -> "Finish the open batch: ${s.draft.shots.size}/${s.draft.size} shots."
                    s.experiment != null -> Optimizer.judge(s, s.experiment).text
                    last == null -> "Record your first batch in the training ground."
                    else -> when (val a = Optimizer.advise(s, last.conditions)) {
                        is Advice.Wait -> a.why
                        is Advice.Change -> "A test is suggested: ${a.param.label} ${a.from} → ${a.to}."
                    }
                },
            )
            Wide("Open Calibrate") { calibrate() }
        }
        if (last != null) Glass("Latest batch") {
            Note(last.conditions.describe())
            Stats(Metrics.of(listOf(last)))
        }
        OutlinedButton({ open("device") }) { Text("Device, DPI and backup") }
    }
}

@Composable
fun Stats(m: Metrics) {
    Line("Headshot rate", "${Optimizer.pct(m.headRate)}  (${m.head}/${m.valid})")
    Line("Hit rate", Optimizer.pct(m.accuracy))
    Line("Body hit rate", Optimizer.pct(m.bodyRate))
    Line("Above / below", "${m.above} / ${m.below}")
    Line("Left / right", "${m.left} / ${m.right}")
    val (low, high) = m.headInterval
    Note("True headshot rate is likely ${Optimizer.pct(low)}–${Optimizer.pct(high)}. Evidence: ${m.confidence}." +
        (m.spread?.let { " Batch spread ±${Math.round(it)} points." } ?: ""))
}
