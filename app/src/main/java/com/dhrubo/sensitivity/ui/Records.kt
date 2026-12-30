package com.dhrubo.sensitivity.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dhrubo.sensitivity.AppViewModel
import com.dhrubo.sensitivity.domain.*
import java.text.DateFormat
import java.util.Date

private fun date(t: Long) = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t))

@Composable
fun Profiles(model: AppViewModel, edit: () -> Unit) {
    val s = model.state
    val active = s.active ?: return
    val context = LocalContext.current
    Page("Profiles") {
        Wide("Edit values (saves a new version)") { edit() }
        OutlinedButton({
            val text = Param.entries.joinToString("\n") { "${it.label}: ${active.values.getValue(it)}" }
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Sensitivity", text))
        }, Modifier.fillMaxWidth()) { Text("Copy active values") }
        s.versions.asReversed().forEach { v ->
            Glass("#${v.id} ${v.note}" + if (v.id == active.id) " · ACTIVE" else "") {
                Note(date(v.time) + (v.parent?.let { " · from #$it" } ?: ""))
                val diff = Param.entries.filter { v.values[it] != active.values[it] }
                if (v.id != active.id) {
                    if (diff.isEmpty()) Note("Same values as active.")
                    diff.forEach { Line(it.label, "${v.values[it]}  (active ${active.values[it]})") }
                    OutlinedButton({ model.restore(v.id) }) { Text("Restore") }
                } else {
                    Note(Param.entries.joinToString(" · ") { "${it.label} ${v.values[it]}" })
                }
            }
        }
    }
}

@Composable
fun History(model: AppViewModel) {
    val s = model.state
    var weapon by remember { mutableStateOf("All") }
    var deleting by remember { mutableStateOf<Int?>(null) }
    val list = s.batches.filter { weapon == "All" || it.conditions.weapon == weapon }
    Page("History") {
        if (s.batches.isEmpty()) Glass { Text("No batches yet.") }
        else Chips(listOf("All") + s.batches.map { it.conditions.weapon }.distinct(), weapon, { it }) { weapon = it }
        if (list.size > 1) Glass("Headshot rate, last ${minOf(list.size, 12)} batches") {
            list.takeLast(12).forEach { b ->
                val m = Metrics.of(listOf(b))
                Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0x22FFFFFF), RoundedCornerShape(5.dp))) {
                    Box(Modifier.fillMaxWidth(m.headRate.toFloat()).fillMaxHeight().background(Accent, RoundedCornerShape(5.dp)))
                }
                Note("${Optimizer.pct(m.headRate)} · profile #${b.versionId}")
            }
            Note("Compare bars only when weapon, range and mode match.")
        }
        if (s.decisions.isNotEmpty()) Glass("Tests you decided") {
            s.decisions.asReversed().forEach { d ->
                Text("${if (d.accepted) "Kept" else "Rejected"}: ${d.param.label} ${d.from} → ${d.to}")
                Note("${d.conditions.describe()}\n${d.result}")
            }
        }
        list.asReversed().forEach { b ->
            Glass("Profile #${b.versionId}" + if (b.unstable) " · unsteady" else "") {
                Note("${date(b.time)}\n${b.conditions.describe()}")
                Stats(Metrics.of(listOf(b)))
                if (b.unstable) Note("Not used for suggestions or comparisons.")
                TextButton({ deleting = b.id }) { Text("Delete") }
            }
        }
    }
    deleting?.let { id ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this batch?") },
            confirmButton = { TextButton({ model.deleteBatch(id); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } },
        )
    }
}
