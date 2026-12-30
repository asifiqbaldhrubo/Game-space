package com.dhrubo.sensitivity.data

import com.dhrubo.sensitivity.domain.*
import org.json.JSONArray
import org.json.JSONObject

/** The whole database as one versioned JSON document; also the export format. */
object Codec {
    const val SCHEMA = 1

    private fun <T> JSONArray.items(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }
    private fun <T> array(list: List<T>, f: (T) -> Any) = JSONArray().also { a -> list.forEach { a.put(f(it)) } }

    private fun cond(c: Conditions) = JSONObject().put("mode", c.mode.name).put("scope", c.scope.name)
        .put("weapon", c.weapon).put("range", c.range).put("moving", c.moving)
    private fun cond(o: JSONObject) = Conditions(
        Mode.valueOf(o.getString("mode")), Param.valueOf(o.getString("scope")),
        o.getString("weapon"), o.getString("range"), o.getBoolean("moving"),
    )
    private fun batch(b: Batch) = JSONObject().put("id", b.id).put("version", b.versionId).put("time", b.time)
        .put("conditions", cond(b.conditions)).put("size", b.size).put("unstable", b.unstable)
        .put("shots", array(b.shots) { it.name })
    private fun batch(o: JSONObject): Batch {
        val s = o.getJSONArray("shots")
        return Batch(
            o.getInt("id"), o.getInt("version"), o.getLong("time"), cond(o.getJSONObject("conditions")),
            o.getInt("size"), (0 until s.length()).map { Outcome.valueOf(s.getString(it)) }, o.getBoolean("unstable"),
        )
    }

    fun encode(s: AppState): String = JSONObject()
        .put("schema", SCHEMA).put("active", s.activeId).put("confirmed", s.confirmed)
        .put("dpi", s.dpi ?: JSONObject.NULL)
        .put("versions", array(s.versions) { v ->
            JSONObject().put("id", v.id).put("parent", v.parent ?: JSONObject.NULL).put("note", v.note).put("time", v.time)
                .put("values", JSONObject().also { o -> v.values.forEach { (k, x) -> o.put(k.name, x) } })
        })
        .put("batches", array(s.batches, ::batch))
        .put("draft", s.draft?.let(::batch) ?: JSONObject.NULL)
        .put("experiment", s.experiment?.let { e ->
            JSONObject().put("param", e.param.name).put("from", e.from).put("to", e.to).put("base", e.baseId)
                .put("trial", e.trialId).put("conditions", cond(e.conditions)).put("reason", e.reason)
        } ?: JSONObject.NULL)
        .put("decisions", array(s.decisions) { d ->
            JSONObject().put("param", d.param.name).put("from", d.from).put("to", d.to)
                .put("conditions", cond(d.conditions)).put("accepted", d.accepted).put("result", d.result).put("time", d.time)
        })
        .toString()

    /** Throws on anything malformed, so a bad import never replaces good data. */
    fun decode(text: String): AppState {
        val o = JSONObject(text)
        require(o.getInt("schema") == SCHEMA) { "Unsupported file version" }
        val versions = o.getJSONArray("versions").items { v ->
            val values = v.getJSONObject("values")
            Version(
                v.getInt("id"), if (v.isNull("parent")) null else v.getInt("parent"),
                Param.entries.associateWith { p ->
                    values.getInt(p.name).also { require(it in 0..p.max) { "${p.label} out of range" } }
                },
                v.getString("note"), v.getLong("time"),
            )
        }
        val state = AppState(
            versions = versions,
            activeId = o.getInt("active"),
            confirmed = o.getBoolean("confirmed"),
            dpi = if (o.isNull("dpi")) null else o.getInt("dpi"),
            batches = o.getJSONArray("batches").items(::batch),
            draft = if (o.isNull("draft")) null else batch(o.getJSONObject("draft")),
            experiment = if (o.isNull("experiment")) null else o.getJSONObject("experiment").let { e ->
                Experiment(
                    Param.valueOf(e.getString("param")), e.getInt("from"), e.getInt("to"), e.getInt("base"),
                    e.getInt("trial"), cond(e.getJSONObject("conditions")), e.getString("reason"),
                )
            },
            decisions = o.getJSONArray("decisions").items { d ->
                Decision(
                    Param.valueOf(d.getString("param")), d.getInt("from"), d.getInt("to"), cond(d.getJSONObject("conditions")),
                    d.getBoolean("accepted"), d.getString("result"), d.getLong("time"),
                )
            },
        )
        val ids = versions.map { it.id }.toSet()
        require(ids.size == versions.size) { "Duplicate profile ids" }
        require(versions.isEmpty() || state.activeId in ids) { "Active profile is missing" }
        require(state.batches.all { it.versionId in ids }) { "A batch points to a missing profile" }
        require(state.experiment?.let { it.baseId in ids && it.trialId in ids } != false) { "Broken test" }
        return state
    }
}
