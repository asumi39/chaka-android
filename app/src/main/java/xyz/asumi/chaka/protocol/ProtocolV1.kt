package xyz.asumi.chaka.protocol

/**
 * Kotlin models mirroring `chaka-core/protocol/v1` ("1.0").
 */
object ProtocolV1 {
    const val VERSION = "1.0"
}

data class Quota(
    val uploadBytes: Long,
    val downloadBytes: Long,
    val totalBytes: Long,
    val expireUnix: Long,
)

data class AccountInfo(
    val bound: Boolean,
    val baseUrl: String?,
    val title: String?,
    val updateIntervalSecs: Int?,
    val lastRefreshUnix: Long?,
    val quota: Quota,
)

data class NodeItem(
    val name: String,
    val delayMs: Int? = null,
)

data class NodeGroup(
    val id: String,
    val label: String,
    val nodes: List<NodeItem>,
)

data class TailnetProfile(
    val id: String,
    val name: String,
    val driver: String, // always "embedded" on Android
    val hostname: String? = null,
    val controlUrl: String? = null,
    val acceptRoutes: Boolean = true,
    val exitNode: String? = null,
    val ips: List<String>? = null,
    val active: Boolean = false,
    val status: String? = null,
)

data class StateSnapshot(
    val connected: Boolean,
    val trayState: String, // "off" | "proxy" | "proxy_tailnet"
    val mode: String,      // "rule" | "global"
    val tunnelMode: String,
    val selectedNode: String,
    val account: AccountInfo,
    val groups: List<NodeGroup>,
    val tailnets: List<TailnetProfile>,
    val activeTailnetId: String? = null,
    val systemTailscaleAvailable: Boolean = false,
    val lastError: String? = null,
    val updatedAtUnix: Long = 0L,
)
