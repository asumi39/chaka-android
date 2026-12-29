package xyz.asumi.chaka

import org.junit.Assert.assertEquals
import org.junit.Test
import xyz.asumi.chaka.core.LatencyGrade
import xyz.asumi.chaka.core.LatencyTier

class LatencyTierTests {
    @Test
    fun fourTierHttpsThresholdsMatchEcosystem() {
        assertEquals(LatencyGrade.Positive, LatencyTier.grade(0))
        assertEquals(LatencyGrade.Positive, LatencyTier.grade(299))
        assertEquals("#3ECF8E", LatencyTier.colorHex(120))

        assertEquals(LatencyGrade.Warning, LatencyTier.grade(300))
        assertEquals(LatencyGrade.Warning, LatencyTier.grade(699))
        assertEquals("#F0B429", LatencyTier.colorHex(450))

        assertEquals(LatencyGrade.Slow, LatencyTier.grade(700))
        assertEquals(LatencyGrade.Slow, LatencyTier.grade(1199))
        assertEquals("#F0883E", LatencyTier.colorHex(900))

        assertEquals(LatencyGrade.Danger, LatencyTier.grade(1200))
        assertEquals(LatencyGrade.Danger, LatencyTier.grade(-1))
        assertEquals("#EF7A82", LatencyTier.colorHex(-1))
    }
}
