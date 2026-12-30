package com.dhrubo.sensitivity.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dhrubo.sensitivity.AppViewModel
import com.dhrubo.sensitivity.domain.Param

/** Values read from the supplied game screenshots, in Param order. They differ, so the player picks. */
private val shots = listOf(
    "Screenshot: 2X 164" to listOf(168, 163, 164, 142, 83, 110, 49),
    "Screenshot: 2X 170" to listOf(168, 163, 170, 148, 83, 110, 49),
    "Screenshot: 2X 182" to listOf(164, 159, 182, 160, 10, 110, 49),
)

@Composable
fun Setup(model: AppViewModel, done: () -> Unit) {
    val current = model.state.active
    var text by rememberSaveable {
        mutableStateOf(ArrayList(Param.entries.mapIndexed { i, p -> (current?.values?.get(p) ?: shots[0].second[i]).toString() }))
    }
    var dpi by rememberSaveable { mutableStateOf(model.state.dpi?.toString() ?: "") }
    val valid = Param.entries.indices.all { i -> text[i].toIntOrNull()?.let { it in 0..Param.entries[i].max } == true }

    Page(if (current == null) "Your settings" else "Edit values") {
        Glass("Start from a screenshot") {
            Note("Your screenshots show three different sets. Pick one, then check every number against the game.")
            Chips(shots, shots.firstOrNull { s -> s.second.map(Int::toString) == text }, { it?.first ?: "" }) { s ->
                if (s != null) text = ArrayList(s.second.map(Int::toString))
            }
        }
        Glass("In-game values") {
            Param.entries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { p ->
                        Number(p.label, text[p.ordinal], Modifier.weight(1f)) { v ->
                            text = ArrayList(text).also { it[p.ordinal] = v }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Number("DPI (optional)", dpi) { dpi = it }
        }
        if (!valid) Text("Sensitivity is 0–200 and fire button is 0–100.")
        Wide("I checked these, save", valid) {
            model.saveValues(Param.entries.associateWith { text[it.ordinal].toInt() }, dpi.toIntOrNull())
            done()
        }
    }
}
