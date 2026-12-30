package com.dhrubo.sensitivity

import com.dhrubo.sensitivity.data.Codec
import com.dhrubo.sensitivity.domain.*
import com.dhrubo.sensitivity.domain.Outcome.*
import org.junit.Assert.*
import org.junit.Test

class EngineTest {
    private val c = Conditions(Mode.DRAG, Param.GENERAL, "M1887", "10 m", false)
    private fun values(general: Int = 168) = Param.entries.associateWith { if (it == Param.GENERAL) general else 49 }
    private fun shots(vararg n: Pair<Outcome, Int>) = n.flatMap { (o, k) -> List(k) { o } }
    private fun batch(id: Int, v: Int, s: List<Outcome>, unstable: Boolean = false) = Batch(id, v, 0, c, s.size, s, unstable)
    private fun state(vararg b: Batch) = AppState(listOf(Version(1, null, values(), "Baseline", 0)), 1, b.toList(), confirmed = true)

    @Test fun metrics() {
        val m = Metrics.of(listOf(batch(1, 1, shots(HEAD to 8, BODY to 4, ABOVE to 4, BELOW to 2, LEFT to 1, RIGHT to 1, UNCERTAIN to 2))))
        assertEquals(20, m.valid)
        assertEquals(0.4, m.headRate, 1e-9)
        assertEquals(0.6, m.accuracy, 1e-9)
        assertEquals(0.1, m.verticalBias, 1e-9)
        assertEquals(0.0, m.horizontalBias, 1e-9)
        assertEquals(0.219, m.headInterval.first, 0.001)
        assertEquals(0.613, m.headInterval.second, 0.001)
    }

    @Test fun emptyIsSafe() {
        val m = Metrics.of(emptyList())
        assertEquals(0.0, m.headRate, 0.0)
        assertEquals("Low", m.confidence)
    }

    @Test fun highMissesLowerSensitivity() {
        val s = shots(HEAD to 8, ABOVE to 10, BODY to 2)
        val a = Optimizer.advise(state(batch(1, 1, s), batch(2, 1, s)), c) as Advice.Change
        assertEquals(164, a.to)
    }

    @Test fun unsteadyBatchesAreIgnored() {
        val s = shots(ABOVE to 20)
        assertTrue(Optimizer.advise(state(batch(1, 1, s, true), batch(2, 1, s, true)), c) is Advice.Wait)
    }

    @Test fun rejectedStepIsHalved() {
        val s = shots(BELOW to 12, HEAD to 8)
        val base = state(batch(1, 1, s), batch(2, 1, s))
        val tried = base.copy(decisions = listOf(Decision(Param.GENERAL, 168, 172, c, false, "", 0)))
        assertEquals(170, (Optimizer.advise(tried, c) as Advice.Change).to)
    }

    @Test fun neverLeavesTheSlider() {
        val s = shots(BELOW to 20)
        val top = state(batch(1, 1, s), batch(2, 1, s)).copy(versions = listOf(Version(1, null, values(200), "", 0)))
        assertTrue(Optimizer.advise(top, c) is Advice.Wait)
    }

    @Test fun judgeNeedsEvidenceThenCompares() {
        val e = Experiment(Param.GENERAL, 168, 164, 1, 2, c, "")
        val old = shots(HEAD to 4, ABOVE to 16)
        val new = shots(HEAD to 14, BODY to 6)
        val one = state(batch(1, 1, old), batch(2, 1, old), batch(3, 2, new))
        assertFalse(Optimizer.judge(one, e).ready)
        val two = one.copy(batches = one.batches + batch(4, 2, new))
        assertTrue(Optimizer.judge(two, e).text.endsWith("Likely better."))
    }

    @Test fun backupRoundTripAndValidation() {
        val s = state(batch(1, 1, shots(HEAD to 3, UNCERTAIN to 1))).copy(
            dpi = 432, draft = batch(2, 1, shots(BODY to 1)),
            decisions = listOf(Decision(Param.GENERAL, 168, 164, c, true, "ok", 5)),
        )
        assertEquals(s, Codec.decode(Codec.encode(s)))
        assertThrows(Exception::class.java) { Codec.decode("{}") }
        assertThrows(Exception::class.java) { Codec.decode(Codec.encode(s).replace("\"GENERAL\":168", "\"GENERAL\":999")) }
        assertThrows(Exception::class.java) { Codec.decode(Codec.encode(s.copy(activeId = 9))) }
    }
}
