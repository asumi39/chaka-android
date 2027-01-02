package xyz.asumi.chaka.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import xyz.asumi.chaka.protocol.AddEmbeddedTailnetParams
import xyz.asumi.chaka.protocol.BindAccountParams
import xyz.asumi.chaka.protocol.CheckUpdateParams
import xyz.asumi.chaka.protocol.DelayReport
import xyz.asumi.chaka.protocol.DiagResult
import xyz.asumi.chaka.protocol.LogLevelResult
import xyz.asumi.chaka.protocol.LogsResult
import xyz.asumi.chaka.protocol.LogsSetLevelParams
import xyz.asumi.chaka.protocol.LogsTailParams
import xyz.asumi.chaka.protocol.OkResult
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.protocol.RpcException
import xyz.asumi.chaka.protocol.RpcRequest
import xyz.asumi.chaka.protocol.RpcResponse
import xyz.asumi.chaka.protocol.SelectNodeParams
import xyz.asumi.chaka.protocol.SetModeParams
import xyz.asumi.chaka.protocol.SetUpdateConfigParams
import xyz.asumi.chaka.protocol.StartTailnetLoginParams
import xyz.asumi.chaka.protocol.StateSnapshot
import xyz.asumi.chaka.protocol.TailnetIdParams
import xyz.asumi.chaka.protocol.TailnetListResult
import xyz.asumi.chaka.protocol.TailnetOptionsParams
import xyz.asumi.chaka.protocol.TailnetProfile
import xyz.asumi.chaka.protocol.TestDelaysParams
import xyz.asumi.chaka.protocol.UpdateInfo
import xyz.asumi.chaka.protocol.VersionInfo
import java.util.concurrent.atomic.AtomicLong

/**
 * Typed JSON-RPC v1 client running synchronously inside ChakaCore.aar on Dispatchers.IO.
 */
class CoreClient(private val bridge: CoreBridge) {
    private val nextId = AtomicLong(1L)

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        coerceInputValues = true
    }

    suspend fun getVersion(): VersionInfo = call("core.version")
    suspend fun fetchState(): StateSnapshot = call("state.get")
    suspend fun bindAccount(input: String): StateSnapshot =
        call("account.bind", json.encodeToJsonElement(BindAccountParams.serializer(), BindAccountParams(input)))

    suspend fun refreshAccount(): StateSnapshot = call("account.refresh")
    suspend fun unbindAccount(): StateSnapshot = call("account.unbind")

    suspend fun connect(): StateSnapshot = call("proxy.connect")
    suspend fun disconnect(): StateSnapshot = call("proxy.disconnect")

    suspend fun setMode(mode: String? = null, tunnelMode: String? = null): StateSnapshot =
        call("proxy.setMode", json.encodeToJsonElement(SetModeParams.serializer(), SetModeParams(mode, tunnelMode)))

    suspend fun selectNode(node: String, group: String = ProtocolV1.DEFAULT_PROXY_GROUP): StateSnapshot =
        call("proxy.selectNode", json.encodeToJsonElement(SelectNodeParams.serializer(), SelectNodeParams(node, group)))

    suspend fun testDelays(url: String? = null, nodes: List<String>? = null): DelayReport =
        call("proxy.testDelays", json.encodeToJsonElement(TestDelaysParams.serializer(), TestDelaysParams(url, nodes)))

    suspend fun reconcileNetwork(): StateSnapshot = call("network.reconcile")

    suspend fun listTailnets(): TailnetListResult = call("tailnet.list")
    suspend fun addEmbeddedTailnet(params: AddEmbeddedTailnetParams): TailnetProfile =
        call("tailnet.addEmbedded", json.encodeToJsonElement(AddEmbeddedTailnetParams.serializer(), params))

    suspend fun startTailnetLogin(params: StartTailnetLoginParams): TailnetProfile =
        call("tailnet.startLogin", json.encodeToJsonElement(StartTailnetLoginParams.serializer(), params))

    suspend fun cancelTailnetLogin(id: String): StateSnapshot =
        call("tailnet.cancelLogin", json.encodeToJsonElement(TailnetIdParams.serializer(), TailnetIdParams(id)))

    suspend fun removeTailnet(id: String): TailnetListResult =
        call("tailnet.remove", json.encodeToJsonElement(TailnetIdParams.serializer(), TailnetIdParams(id)))

    suspend fun switchTailnet(id: String): StateSnapshot =
        call("tailnet.switch", json.encodeToJsonElement(TailnetIdParams.serializer(), TailnetIdParams(id)))

    suspend fun disconnectTailnet(): StateSnapshot = call("tailnet.disconnect")

    suspend fun setTailnetOptions(params: TailnetOptionsParams): TailnetProfile =
        call("tailnet.setOptions", json.encodeToJsonElement(TailnetOptionsParams.serializer(), params))

    suspend fun runDiag(): DiagResult = call("diag.run")

    suspend fun checkUpdate(params: CheckUpdateParams): UpdateInfo =
        call("update.check", json.encodeToJsonElement(CheckUpdateParams.serializer(), params))

    suspend fun setUpdateConfig(params: SetUpdateConfigParams): UpdateInfo =
        call("update.setConfig", json.encodeToJsonElement(SetUpdateConfigParams.serializer(), params))

    suspend fun tailLogs(
        afterSeq: Long? = null,
        limit: Int? = 200,
        level: String? = null,
        source: String? = null,
    ): LogsResult = call(
        "logs.tail",
        json.encodeToJsonElement(
            LogsTailParams.serializer(),
            LogsTailParams(afterSeq = afterSeq, limit = limit, level = level, source = source),
        ),
    )

    suspend fun clearLogs(): OkResult = call("logs.clear")

    suspend fun setLogLevel(level: String): LogLevelResult = call(
        "logs.setLevel",
        json.encodeToJsonElement(LogsSetLevelParams.serializer(), LogsSetLevelParams(level = level)),
    )

    suspend fun shutdown(): OkResult = call("core.shutdown")

    fun decodeSnapshot(rawJson: String): StateSnapshot? =
        runCatching { json.decodeFromString(StateSnapshot.serializer(), rawJson) }.getOrNull()

    private suspend inline fun <reified T> call(method: String, params: JsonElement? = null): T =
        withContext(Dispatchers.IO) {
            val req = RpcRequest(
                id = nextId.getAndIncrement().toString(),
                version = ProtocolV1.VERSION,
                method = method,
                params = params,
            )
            val rawReq = json.encodeToString(req)
            val rawResp = bridge.call(rawReq)
            val resp = json.decodeFromString(RpcResponse.serializer(), rawResp)
            resp.error?.let { err ->
                throw RpcException(err.code, err.message.ifBlank { err.code })
            }
            val resultElem = resp.result
                ?: throw RpcException("empty_result", "Core returned empty result for $method")
            json.decodeFromJsonElement(kotlinx.serialization.serializer<T>(), resultElem)
        }
}
