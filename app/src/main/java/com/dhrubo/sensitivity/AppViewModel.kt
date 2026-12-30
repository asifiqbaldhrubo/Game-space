package com.dhrubo.sensitivity

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.dhrubo.sensitivity.data.Codec
import com.dhrubo.sensitivity.domain.*
import java.io.File

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val file = AtomicFile(File(app.filesDir, "data.json"))

    var state by mutableStateOf(load())
        private set

    private fun load(): AppState {
        if (!file.baseFile.exists()) return AppState()
        return try {
            Codec.decode(file.readFully().decodeToString())
        } catch (e: Exception) {
            // Keep the unreadable file for recovery instead of overwriting it.
            file.baseFile.copyTo(File(file.baseFile.path + ".bad"), overwrite = true)
            say("Saved data could not be read; a copy was kept.")
            AppState()
        }
    }

    private fun say(text: String) = Toast.makeText(getApplication(), text, Toast.LENGTH_LONG).show()

    private fun save(next: AppState) {
        state = next
        val out = file.startWrite()
        try {
            out.write(Codec.encode(next).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            say("Could not save: ${e.message}")
        }
    }

    private fun now() = System.currentTimeMillis()
    private fun nextId() = (state.versions.maxOfOrNull { it.id } ?: 0) + 1

    /** A new profile version; older ones are never changed. */
    fun saveValues(values: Map<Param, Int>, dpi: Int?) {
        val id = nextId()
        val note = if (state.versions.isEmpty()) "Baseline" else "Edited by you"
        val version = Version(id, state.active?.id, values.mapValues { it.key.clamp(it.value) }, note, now())
        save(state.copy(versions = state.versions + version, activeId = id, dpi = dpi, confirmed = true, experiment = null, draft = null))
    }

    fun restore(id: Int) = save(state.copy(activeId = id, experiment = null, draft = null))

    fun startBatch(c: Conditions, size: Int, unstable: Boolean) {
        val id = (state.batches.maxOfOrNull { it.id } ?: 0) + 1
        save(state.copy(draft = Batch(id, state.playingId, now(), c, size, emptyList(), unstable)))
    }

    fun shot(o: Outcome) = state.draft?.let { d ->
        if (d.shots.size < d.size) save(state.copy(draft = d.copy(shots = d.shots + o)))
    }
    fun undo() = state.draft?.let { save(state.copy(draft = it.copy(shots = it.shots.dropLast(1)))) }
    fun markUnstable(on: Boolean) = state.draft?.let { save(state.copy(draft = it.copy(unstable = on))) }
    fun finishBatch() = state.draft?.let { if (it.shots.isNotEmpty()) save(state.copy(batches = state.batches + it, draft = null)) }
    fun discardBatch() = save(state.copy(draft = null))
    fun deleteBatch(id: Int) = save(state.copy(batches = state.batches.filterNot { it.id == id }))

    fun startExperiment(param: Param, to: Int, c: Conditions, reason: String) {
        val base = state.active ?: return
        val from = base.values.getValue(param)
        val target = param.clamp(to)
        if (target == from) return say("That is the same value.")
        val id = nextId()
        val trial = Version(id, base.id, base.values + (param to target), "Test: ${param.label} $from → $target", now())
        save(state.copy(versions = state.versions + trial, experiment = Experiment(param, from, target, base.id, id, c, reason), draft = null))
    }

    fun decide(accept: Boolean) {
        val e = state.experiment ?: return
        val result = Optimizer.judge(state, e).text
        save(state.copy(
            activeId = if (accept) e.trialId else e.baseId,
            experiment = null,
            draft = null,
            decisions = state.decisions + Decision(e.param, e.from, e.to, e.conditions, accept, result, now()),
        ))
    }

    fun export(uri: Uri) = try {
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Codec.encode(state).encodeToByteArray()) }
        say("Backup saved")
    } catch (e: Exception) {
        say("Export failed: ${e.message}")
    }

    fun import(uri: Uri) = try {
        val text = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        save(Codec.decode(text))
        say("Backup restored")
    } catch (e: Exception) {
        say("Import failed, nothing changed: ${e.message}")
    }
}
