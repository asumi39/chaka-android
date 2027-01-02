package xyz.asumi.chaka.core

import xyz.asumi.chaka.protocol.LogEntry
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Bounded, thread-safe in-memory ring buffer for client-side diagnostic logs.
 */
class ClientLogBuffer(private val capacity: Int = 300) {
    private val effectiveCap = capacity.coerceAtLeast(1)
    private val entries = ArrayDeque<LogEntry>(effectiveCap)
    private var seq = 0L

    @Synchronized
    fun append(level: String, message: String) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        val clipped = if (trimmed.length > MAX_MESSAGE_LEN) {
            trimmed.take(MAX_MESSAGE_LEN - 3) + "..."
        } else {
            trimmed
        }
        seq += 1L
        val ts = TIME_FMT.format(Instant.now())
        entries.addLast(
            LogEntry(
                seq = SEQ_NAMESPACE_BASE + seq,
                time = ts,
                level = normalizeLevel(level),
                source = "client",
                message = clipped,
            ),
        )
        while (entries.size > effectiveCap) {
            entries.removeFirst()
        }
    }

    @Synchronized
    fun snapshot(): List<LogEntry> = entries.toList()

    @Synchronized
    fun clear() {
        entries.clear()
    }

    companion object {
        private const val SEQ_NAMESPACE_BASE = 1_000_000_000L
        private const val MAX_MESSAGE_LEN = 1024
        private val TIME_FMT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

        private fun normalizeLevel(raw: String?): String = when (raw?.trim()?.lowercase()) {
            "debug" -> "debug"
            "warn", "warning" -> "warn"
            "error", "err" -> "error"
            else -> "info"
        }
    }
}
