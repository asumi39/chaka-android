package xyz.asumi.chaka.core

/**
 * Calibrated 4-tier latency grading matching macOS ChakaTheme.latencyColor(ms:)
 * and Windows LatencyTier.cs (tuned for HTTPS URL-test RTTs).
 */
enum class LatencyGrade {
    Positive,
    Warning,
    Slow,
    Danger,
}

object LatencyTier {
    const val POSITIVE_HEX = "#3ECF8E"
    const val WARNING_HEX = "#F0B429"
    const val SLOW_HEX = "#F0883E"
    const val DANGER_HEX = "#EF7A82"

    fun grade(ms: Int): LatencyGrade = when {
        ms < 0 -> LatencyGrade.Danger
        ms < 300 -> LatencyGrade.Positive
        ms < 700 -> LatencyGrade.Warning
        ms < 1200 -> LatencyGrade.Slow
        else -> LatencyGrade.Danger
    }

    fun colorHex(ms: Int): String = when (grade(ms)) {
        LatencyGrade.Positive -> POSITIVE_HEX
        LatencyGrade.Warning -> WARNING_HEX
        LatencyGrade.Slow -> SLOW_HEX
        LatencyGrade.Danger -> DANGER_HEX
    }
}
