package com.dhrubo.sensitivity.domain

/** Slider bounds: sensitivity 0..200 as seen in the in-game screen, fire button size 0..100 %. */
enum class Param(val label: String, val max: Int) {
    GENERAL("General", 200), RED_DOT("Red Dot", 200), X2("2X Scope", 200), X4("4X Scope", 200),
    SNIPER("Sniper Scope", 200), FREE_LOOK("Free Camera", 200), FIRE_BUTTON("Fire button size %", 100);
    fun clamp(v: Int) = v.coerceIn(0, max)
}

enum class Mode(val label: String) { DRAG("Drag"), ONE_TAP("One tap"), SECOND_SHOT("2nd shot"), SCOPED("Scoped") }

enum class Outcome(val label: String) {
    HEAD("Headshot"), BODY("Body"), ABOVE("Above"), BELOW("Below"), LEFT("Left"), RIGHT("Right"), UNCERTAIN("Not sure")
}

data class Version(val id: Int, val parent: Int?, val values: Map<Param, Int>, val note: String, val time: Long)

/** Batches are only compared when all of these match. */
data class Conditions(val mode: Mode, val scope: Param, val weapon: String, val range: String, val moving: Boolean) {
    fun describe() = "${mode.label} · ${scope.label} · $weapon · $range · ${if (moving) "moving" else "standing"}"
}

data class Batch(
    val id: Int, val versionId: Int, val time: Long, val conditions: Conditions,
    val size: Int, val shots: List<Outcome>, val unstable: Boolean,
)

data class Experiment(
    val param: Param, val from: Int, val to: Int, val baseId: Int, val trialId: Int,
    val conditions: Conditions, val reason: String,
)

/** A decided experiment, kept so failed ideas are not repeated. */
data class Decision(
    val param: Param, val from: Int, val to: Int, val conditions: Conditions,
    val accepted: Boolean, val result: String, val time: Long,
)

data class AppState(
    val versions: List<Version> = emptyList(),
    val activeId: Int = 0,
    val batches: List<Batch> = emptyList(),
    val draft: Batch? = null,
    val experiment: Experiment? = null,
    val decisions: List<Decision> = emptyList(),
    val dpi: Int? = null,
    val confirmed: Boolean = false,
) {
    val active get() = versions.firstOrNull { it.id == activeId }
    fun version(id: Int) = versions.firstOrNull { it.id == id }
    /** While a test is running, shots belong to the trial values. */
    val playingId get() = experiment?.trialId ?: activeId
}
