package xyz.asumi.chaka.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import xyz.asumi.chaka.core.FlagCode
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Kotlin models mirroring `chaka-core/protocol/v1` ("1.0") 1:1.
 */
object ProtocolV1 {
    const val VERSION = "1.0"
    const val DEFAULT_PROXY_GROUP = "PROXY"

    const val TRAY_OFF = "off"
    const val TRAY_PROXY = "proxy"
    const val TRAY_PROXY_TAILNET = "proxy_tailnet"

    const val MODE_RULE = "rule"
    const val MODE_GLOBAL = "global"

    const val TUNNEL_SYSTEM_PROXY = "system_proxy"
    const val TUNNEL_TUN = "tun"

    const val DRIVER_EMBEDDED = "embedded"
    const val DRIVER_SYSTEM = "system"

    const val UPDATE_UNCONFIGURED = "unconfigured"
    const val UPDATE_UP_TO_DATE = "up_to_date"
    const val UPDATE_AVAILABLE = "update_available"
    const val UPDATE_REQUIRED = "update_required"
    const val UPDATE_ERROR = "error"

    const val HELPER_NOT_INSTALLED = "not_installed"
    const val HELPER_READY = "ready"
    const val HELPER_OUTDATED = "outdated"
    const val HELPER_INCOMPATIBLE = "incompatible"
    const val HELPER_LEGACY = "legacy"
}

enum class SettingsTabId {
    General,
    Network,
    Updates,
    Account,
}

@Serializable
data class OkResult(
    @SerialName("ok") val ok: Boolean = false,
)

@Serializable
data class VersionInfo(
    @SerialName("coreVersion") val coreVersion: String = "",
    @SerialName("protocolVersion") val protocolVersion: String = "",
    @SerialName("minMihomoVersion") val minMihomoVersion: String = "",
    @SerialName("kernelMode") val kernelMode: String = "",
    @SerialName("binarySha256") val binarySha256: String? = null,
    @SerialName("pid") val pid: Int? = null,
)

@Serializable
data class HelperInfo(
    @SerialName("status") val status: String = ProtocolV1.HELPER_READY,
    @SerialName("installed") val installed: Boolean = false,
    @SerialName("upToDate") val upToDate: Boolean = false,
    @SerialName("legacyDetected") val legacyDetected: Boolean? = null,
    @SerialName("helperVersion") val helperVersion: String? = null,
    @SerialName("mihomoVersion") val mihomoVersion: String? = null,
    @SerialName("expectedMihomo") val expectedMihomo: String? = null,
    @SerialName("binarySha256") val binarySha256: String? = null,
    @SerialName("expectedSha256") val expectedSha256: String? = null,
)

@Serializable
data class DailyTrafficPoint(
    @SerialName("day") val day: String = "",
    @SerialName("uploadBytes") val uploadBytes: Long = 0L,
    @SerialName("downloadBytes") val downloadBytes: Long = 0L,
) {
    val totalBytes: Long get() = uploadBytes + downloadBytes
}

@Serializable
data class Quota(
    @SerialName("uploadBytes") val uploadBytes: Long = 0L,
    @SerialName("downloadBytes") val downloadBytes: Long = 0L,
    @SerialName("totalBytes") val totalBytes: Long = 0L,
    @SerialName("expireUnix") val expireUnix: Long = 0L,
) {
    val usedBytes: Long get() = (uploadBytes + downloadBytes).coerceAtLeast(0L)
    val isUnlimited: Boolean get() = totalBytes <= 0L
    val isOverQuota: Boolean get() = !isUnlimited && usedBytes > totalBytes
    val fraction: Double
        get() = if (isUnlimited) 0.0 else (usedBytes.toDouble() / totalBytes.toDouble()).coerceIn(0.0, 1.0)
    val usedLabel: String get() = ByteFormat.human(usedBytes)
    val totalLabel: String get() = if (isUnlimited) "Unlimited" else ByteFormat.human(totalBytes)
    val percentLabel: String get() = if (isUnlimited) "" else "${(fraction * 100.0).roundToInt()}%"
}

@Serializable
data class AccountInfo(
    @SerialName("bound") val bound: Boolean = false,
    @SerialName("code") val code: String? = null,
    @SerialName("expiresAt") val expiresAt: String? = null,
    @SerialName("baseUrl") val baseUrl: String? = null,
    @SerialName("service") val service: String? = null,
    @SerialName("portalUrl") val portalUrl: String? = null,
    @SerialName("delayTestUrl") val delayTestUrl: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("configEtag") val configEtag: String? = null,
    @SerialName("updateIntervalSecs") val updateIntervalSecs: Int? = null,
    @SerialName("lastRefreshUnix") val lastRefreshUnix: Long? = null,
    @SerialName("quota") val quota: Quota = Quota(),
    @SerialName("dailyTraffic") val dailyTraffic: List<DailyTrafficPoint> = emptyList(),
) {
    val displayName: String get() = code?.takeIf { it.isNotBlank() } ?: "Chaka"

    val serviceHost: String?
        get() {
            service?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            val raw = baseUrl?.trim().orEmpty()
            if (raw.isEmpty()) return null
            return runCatching {
                URI(raw).host?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }
}

@Serializable
data class NodeItem(
    @SerialName("name") val name: String = "",
    @SerialName("title") val title: String? = null,
    @SerialName("subtitle") val subtitle: String? = null,
    @SerialName("region") val region: String? = null,
    @SerialName("regionFlag") val regionFlag: String? = null,
    @SerialName("tier") val tier: String? = null,
    @SerialName("protocol") val protocol: String? = null,
    @SerialName("encrypted") val encrypted: Boolean? = null,
    @SerialName("delayMs") val delayMs: Int? = null,
) {
    val displayTitle: String get() = title?.takeIf { it.isNotBlank() } ?: name
    val countryCode: String? get() = FlagCode.extractIsoCode(regionFlag, region, name)
    val flagEmoji: String?
        get() = regionFlag?.takeIf { it.isNotBlank() } ?: countryCode?.let { FlagCode.isoToFlagEmoji(it) }
    val isEncrypted: Boolean get() = encrypted == true

    val compactTag: String?
        get() = when (tier?.lowercase(Locale.ROOT)) {
            "cdn" -> "Relay"
            "residential", "resi" -> "Residential"
            else -> null
        }
}

@Serializable
data class NodeGroup(
    @SerialName("id") val id: String = "",
    @SerialName("label") val label: String = "",
    @SerialName("nodes") val nodes: List<NodeItem> = emptyList(),
)

@Serializable
data class TailnetProfile(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("driver") val driver: String = ProtocolV1.DRIVER_EMBEDDED,
    @SerialName("hostname") val hostname: String? = null,
    @SerialName("controlUrl") val controlUrl: String? = null,
    @SerialName("acceptRoutes") val acceptRoutes: Boolean = false,
    @SerialName("exitNode") val exitNode: String? = null,
    @SerialName("exitNodeAllowLanAccess") val exitNodeAllowLanAccess: Boolean? = null,
    @SerialName("subnetRoutes") val subnetRoutes: List<String>? = null,
    @SerialName("ips") val ips: List<String>? = null,
    @SerialName("active") val active: Boolean = false,
    @SerialName("authUrl") val authUrl: String? = null,
    @SerialName("status") val status: String? = null,
    @SerialName("error") val error: String? = null,
)

@Serializable
data class UpdateInfo(
    @SerialName("status") val status: String = ProtocolV1.UPDATE_UNCONFIGURED,
    @SerialName("currentVersion") val currentVersion: String = "",
    @SerialName("latestVersion") val latestVersion: String? = null,
    @SerialName("minVersion") val minVersion: String? = null,
    @SerialName("downloadUrl") val downloadUrl: String? = null,
    @SerialName("notesUrl") val notesUrl: String? = null,
    @SerialName("releaseNotes") val releaseNotes: String? = null,
    @SerialName("sha256") val sha256: String? = null,
    @SerialName("feedUrl") val feedUrl: String? = null,
    @SerialName("source") val source: String? = null,
    @SerialName("autoCheck") val autoCheck: Boolean = true,
    @SerialName("checkedAtUnix") val checkedAtUnix: Long? = null,
    @SerialName("error") val error: String? = null,
) {
    val actionUrl: String?
        get() {
            for (raw in listOf(downloadUrl, notesUrl)) {
                val trimmed = raw?.trim().orEmpty()
                if (trimmed.isEmpty()) continue
                val ok = runCatching {
                    val uri = URI(trimmed)
                    val scheme = uri.scheme?.lowercase(Locale.ROOT)
                    (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
                }.getOrDefault(false)
                if (ok) return trimmed
            }
            return null
        }

    val displayLatestVersion: String get() = normalizeVersionLabel(latestVersion)
    val displayMinVersion: String get() = normalizeVersionLabel(minVersion)

    private fun normalizeVersionLabel(raw: String?): String {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return ""
        return if (s.startsWith("v") || s.startsWith("V")) s else "v$s"
    }
}

@Serializable
data class AnnouncementInfo(
    @SerialName("id") val id: String = "",
    @SerialName("title") val title: String? = null,
    @SerialName("url") val url: String = "",
    @SerialName("dismissible") val dismissible: Boolean = true,
    @SerialName("once") val once: Boolean = true,
    @SerialName("width") val width: Int? = null,
    @SerialName("height") val height: Int? = null,
    @SerialName("expiresAt") val expiresAt: String? = null,
) {
    val validUrl: String?
        get() {
            val s = url.trim()
            if (s.isEmpty()) return null
            return runCatching {
                val uri = URI(s)
                if (uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()) {
                    uri.toString()
                } else {
                    null
                }
            }.getOrNull()
        }

    fun isExpired(now: Instant = Instant.now()): Boolean {
        val raw = expiresAt?.trim().orEmpty()
        if (raw.isEmpty()) return false
        return runCatching {
            if (raw.length == 10) {
                val date = LocalDate.parse(raw)
                val endOfDay = date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).minusSeconds(1)
                endOfDay.isBefore(now)
            } else {
                OffsetDateTime.parse(raw).toInstant().isBefore(now)
            }
        }.getOrElse {
            runCatching { Instant.parse(raw).isBefore(now) }.getOrDefault(false)
        }
    }
}

@Serializable
data class StateSnapshot(
    @SerialName("connected") val connected: Boolean = false,
    @SerialName("trayState") val trayState: String = ProtocolV1.TRAY_OFF,
    @SerialName("mode") val mode: String = ProtocolV1.MODE_RULE,
    @SerialName("tunnelMode") val tunnelMode: String = ProtocolV1.TUNNEL_TUN,
    @SerialName("tunPrivileged") val tunPrivileged: Boolean? = null,
    @SerialName("selectedNode") val selectedNode: String = "",
    @SerialName("account") val account: AccountInfo = AccountInfo(),
    @SerialName("groups") val groups: List<NodeGroup> = emptyList(),
    @SerialName("tailnets") val tailnets: List<TailnetProfile> = emptyList(),
    @SerialName("activeTailnetId") val activeTailnetId: String? = null,
    @SerialName("systemTailscaleAvailable") val systemTailscaleAvailable: Boolean = false,
    @SerialName("update") val update: UpdateInfo? = null,
    @SerialName("announcement") val announcement: AnnouncementInfo? = null,
    @SerialName("helper") val helper: HelperInfo? = null,
    @SerialName("lastError") val lastError: String? = null,
    @SerialName("updatedAtUnix") val updatedAtUnix: Long = 0L,
) {
    val activeTailnet: TailnetProfile?
        get() = activeTailnetId?.takeIf { it.isNotEmpty() }?.let { id -> tailnets.firstOrNull { it.id == id } }

    val selectedNodeItem: NodeItem?
        get() {
            for (group in groups) {
                val hit = group.nodes.firstOrNull { it.name == selectedNode }
                if (hit != null) return hit
            }
            return null
        }

    fun isSemanticallyEqual(other: StateSnapshot?): Boolean {
        if (other == null) return false
        return copy(updatedAtUnix = 0L) == other.copy(updatedAtUnix = 0L)
    }
}

// Request / Response envelopes and payloads

@Serializable
data class BindAccountParams(
    @SerialName("input") val input: String,
)

@Serializable
data class SetModeParams(
    @SerialName("mode") val mode: String? = null,
    @SerialName("tunnelMode") val tunnelMode: String? = null,
)

@Serializable
data class SelectNodeParams(
    @SerialName("node") val node: String,
    @SerialName("group") val group: String = ProtocolV1.DEFAULT_PROXY_GROUP,
)

@Serializable
data class TestDelaysParams(
    @SerialName("url") val url: String? = null,
    @SerialName("nodes") val nodes: List<String>? = null,
)

@Serializable
data class DelayReport(
    @SerialName("delays") val delays: Map<String, Int> = emptyMap(),
)

@Serializable
data class TailnetListResult(
    @SerialName("systemAvailable") val systemAvailable: Boolean = false,
    @SerialName("activeId") val activeId: String? = null,
    @SerialName("profiles") val profiles: List<TailnetProfile> = emptyList(),
)

@Serializable
data class StartTailnetLoginParams(
    @SerialName("name") val name: String? = null,
    @SerialName("hostname") val hostname: String? = null,
    @SerialName("acceptRoutes") val acceptRoutes: Boolean = true,
    @SerialName("exitNode") val exitNode: String? = null,
    @SerialName("exitNodeAllowLanAccess") val exitNodeAllowLanAccess: Boolean = false,
    @SerialName("subnetRoutes") val subnetRoutes: List<String>? = null,
)

@Serializable
data class AddEmbeddedTailnetParams(
    @SerialName("name") val name: String,
    @SerialName("hostname") val hostname: String? = null,
    @SerialName("authKey") val authKey: String? = null,
    @SerialName("controlUrl") val controlUrl: String? = null,
    @SerialName("acceptRoutes") val acceptRoutes: Boolean = true,
    @SerialName("exitNode") val exitNode: String? = null,
    @SerialName("exitNodeAllowLanAccess") val exitNodeAllowLanAccess: Boolean = false,
    @SerialName("subnetRoutes") val subnetRoutes: List<String>? = null,
)

@Serializable
data class TailnetIdParams(
    @SerialName("id") val id: String,
)

@Serializable
data class TailnetOptionsParams(
    @SerialName("id") val id: String,
    @SerialName("acceptRoutes") val acceptRoutes: Boolean? = null,
    @SerialName("exitNode") val exitNode: String? = null,
    @SerialName("exitNodeAllowLanAccess") val exitNodeAllowLanAccess: Boolean? = null,
    @SerialName("subnetRoutes") val subnetRoutes: List<String>? = null,
)

@Serializable
data class CheckUpdateParams(
    @SerialName("currentVersion") val currentVersion: String? = null,
    @SerialName("platform") val platform: String? = null,
    @SerialName("force") val force: Boolean = false,
)

@Serializable
data class SetUpdateConfigParams(
    @SerialName("autoCheck") val autoCheck: Boolean? = null,
)

@Serializable
data class DiagResult(
    @SerialName("ok") val ok: Boolean = false,
    @SerialName("rttMs") val rttMs: Long = 0L,
    @SerialName("clientIp") val clientIp: String? = null,
    @SerialName("ipFamily") val ipFamily: String? = null,
    @SerialName("geo") val geo: String? = null,
    @SerialName("isExitIp") val isExitIp: Boolean = false,
    @SerialName("serverTimeIso") val serverTimeIso: String? = null,
    @SerialName("errorMessage") val errorMessage: String? = null,
)

@Serializable
data class RpcRequest(
    @SerialName("id") val id: String,
    @SerialName("version") val version: String = ProtocolV1.VERSION,
    @SerialName("method") val method: String,
    @SerialName("params") val params: JsonElement? = null,
)

@Serializable
data class RpcError(
    @SerialName("code") val code: String = "",
    @SerialName("message") val message: String = "",
)

class RpcException(val code: String, override val message: String) : Exception(message)

@Serializable
data class RpcResponse(
    @SerialName("id") val id: String = "",
    @SerialName("version") val version: String = "",
    @SerialName("result") val result: JsonElement? = null,
    @SerialName("error") val error: RpcError? = null,
)

object ByteFormat {
    private val units = arrayOf("B", "KB", "MB", "GB", "TB")

    fun human(bytes: Long): String {
        var scaled = bytes.coerceAtLeast(0L).toDouble()
        var idx = 0
        while (scaled >= 1024.0 && idx < units.lastIndex) {
            scaled /= 1024.0
            idx++
        }
        return if (idx == 0) {
            "${scaled.toInt()} B"
        } else {
            String.format(Locale.US, "%.1f %s", scaled, units[idx])
        }
    }
}

@Serializable
data class LogEntry(
    @SerialName("seq") val seq: Long = 0L,
    @SerialName("time") val time: String = "",
    @SerialName("level") val level: String = "info",
    @SerialName("source") val source: String = "core",
    @SerialName("message") val message: String = "",
)

@Serializable
data class LogsTailParams(
    @SerialName("afterSeq") val afterSeq: Long? = null,
    @SerialName("limit") val limit: Int? = null,
    @SerialName("level") val level: String? = null,
    @SerialName("source") val source: String? = null,
)

@Serializable
data class LogsSetLevelParams(
    @SerialName("level") val level: String,
)

@Serializable
data class LogLevelResult(
    @SerialName("logLevel") val logLevel: String = "warn",
)

@Serializable
data class RuntimeStats(
    @SerialName("coreVersion") val coreVersion: String = "",
    @SerialName("goos") val goos: String = "",
    @SerialName("goarch") val goarch: String = "",
    @SerialName("pid") val pid: Int = 0,
    @SerialName("uptimeSeconds") val uptimeSeconds: Long = 0L,
    @SerialName("heapAllocBytes") val heapAllocBytes: Long = 0L,
    @SerialName("heapSysBytes") val heapSysBytes: Long = 0L,
    @SerialName("numGC") val numGC: Long = 0L,
    @SerialName("goroutines") val goroutines: Long = 0L,
    @SerialName("gomaxprocs") val gomaxprocs: Long = 0L,
    @SerialName("uploadBytes") val uploadBytes: Long = 0L,
    @SerialName("downloadBytes") val downloadBytes: Long = 0L,
    @SerialName("connections") val connections: Long = 0L,
    @SerialName("mobileMode") val mobileMode: Boolean = false,
)

@Serializable
data class LogsResult(
    @SerialName("entries") val entries: List<LogEntry> = emptyList(),
    @SerialName("nextSeq") val nextSeq: Long = 0L,
    @SerialName("dropped") val dropped: Long? = null,
    @SerialName("logLevel") val logLevel: String = "warn",
    @SerialName("stats") val stats: RuntimeStats? = null,
)
