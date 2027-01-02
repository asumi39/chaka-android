package xyz.asumi.chaka.state

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.asumi.chaka.BuildConfig
import xyz.asumi.chaka.core.AppLanguage
import xyz.asumi.chaka.core.AppPreferences
import xyz.asumi.chaka.core.AppUpdatePhase
import xyz.asumi.chaka.core.AppUpdateStage
import xyz.asumi.chaka.core.AppUpdaterCore
import xyz.asumi.chaka.core.ClientLogBuffer
import xyz.asumi.chaka.core.CoreBridge
import xyz.asumi.chaka.core.CoreClient
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.ResolvedLocale
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.AddEmbeddedTailnetParams
import xyz.asumi.chaka.protocol.AnnouncementInfo
import xyz.asumi.chaka.protocol.CheckUpdateParams
import xyz.asumi.chaka.protocol.DiagResult
import xyz.asumi.chaka.protocol.LogEntry
import xyz.asumi.chaka.protocol.LogsResult
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.protocol.SetUpdateConfigParams
import xyz.asumi.chaka.protocol.SettingsTabId
import xyz.asumi.chaka.protocol.StartTailnetLoginParams
import xyz.asumi.chaka.protocol.StateSnapshot
import xyz.asumi.chaka.protocol.TailnetProfile
import xyz.asumi.chaka.protocol.UpdateInfo
import xyz.asumi.chaka.protocol.VersionInfo
import xyz.asumi.chaka.tile.ChakaTileService
import xyz.asumi.chaka.updater.AndroidAppUpdater
import xyz.asumi.chaka.updater.InstallPermissionRequiredException
import xyz.asumi.chaka.vpn.ChakaVpnService
import java.io.File

enum class BootstrapPhase {
    Loading,
    Failed,
    Ready,
}

data class AppUiState(
    val phase: BootstrapPhase = BootstrapPhase.Loading,
    val bootstrapError: String? = null,
    val state: StateSnapshot? = null,
    val versionInfo: VersionInfo? = null,
    val delays: Map<String, Int> = emptyMap(),
    val isBootstrapping: Boolean = false,
    val isBusy: Boolean = false,
    val isTestingDelays: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val errorMessage: String? = null,
    val updateError: String? = null,
    val lastDiag: DiagResult? = null,
    val updatePhase: AppUpdatePhase = AppUpdatePhase.Idle,
    val activeAnnouncement: AnnouncementInfo? = null,
    val language: AppLanguage = AppLanguage.System,
    val autoConnectOnBoot: Boolean = false,
    val autoInstallUpdates: Boolean = true,
    val dismissedUpdateVersion: String? = null,
    val dismissedAnnouncements: Set<String> = emptySet(),
    val sessionDismissedAnnouncements: Set<String> = emptySet(),
    val selectedSettingsTab: SettingsTabId = SettingsTabId.General,
    val appVersion: String = BuildConfig.CHAKA_VERSION,
) {
    val locale: ResolvedLocale get() = language.resolve()
    val l10n: L10n get() = L10n.forLocale(locale)
    val isConnected: Boolean get() = state?.connected == true
    val isBound: Boolean get() = state?.account?.bound == true
    val trayState: String get() = state?.trayState ?: ProtocolV1.TRAY_OFF
    val updateInfo: UpdateInfo? get() = state?.update
    val hasUpdateAttention: Boolean
        get() = updateInfo?.status == ProtocolV1.UPDATE_AVAILABLE ||
            updateInfo?.status == ProtocolV1.UPDATE_REQUIRED
    val hasPendingTailnetAuth: Boolean
        get() = state?.tailnets?.any { it.status == "starting" || it.status == "needs_auth" } == true
    val visibleError: String?
        get() = errorMessage?.takeIf { it.isNotEmpty() } ?: state?.lastError?.takeIf { it.isNotEmpty() }
    val canSelfUpdateCurrentOffer: Boolean
        get() = updateInfo?.let { AppUpdaterCore.canInteractiveInstall(it) } == true

    val visibleUpdateBanner: UpdateInfo?
        get() {
            val info = state?.update ?: return null
            if (info.status == ProtocolV1.UPDATE_REQUIRED) return info
            if (info.status == ProtocolV1.UPDATE_AVAILABLE) {
                return if (info.latestVersion == dismissedUpdateVersion) null else info
            }
            return null
        }

    val pendingAnnouncement: AnnouncementInfo?
        get() {
            val ann = state?.announcement ?: return null
            if (ann.validUrl == null || ann.isExpired()) return null
            if (ann.id in sessionDismissedAnnouncements) return null
            if (ann.once && ann.id in dismissedAnnouncements) return null
            return ann
        }

    val activeLineDelay: Int?
        get() {
            val item = state?.selectedNodeItem ?: return null
            val d = delays[item.name] ?: item.delayMs ?: 0
            return d.takeIf { it != 0 }
        }
}

class AppStore(
    private val context: Context,
    private val bridge: CoreBridge,
    private val client: CoreClient,
    private val prefs: AppPreferences,
    private val updater: AndroidAppUpdater,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val clientLogs = ClientLogBuffer()
    private var pollJob: Job? = null
    private var updateStageJob: Job? = null
    private var autoStagedVersion: String? = null
    private var lastRetryAction: (() -> Unit)? = null
    private var isInitialized = false

    private val _uiState = MutableStateFlow(
        AppUiState(
            language = prefs.language,
            autoConnectOnBoot = prefs.isAutoConnectOnBootEnabled(File(context.filesDir, "account.json").isFile),
            autoInstallUpdates = prefs.autoInstallUpdates,
            dismissedUpdateVersion = prefs.dismissedUpdateVersion,
            dismissedAnnouncements = prefs.dismissedAnnouncements,
        ),
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    val hasRetryAction: Boolean get() = lastRetryAction != null

    fun start(force: Boolean = false) {
        if (!force && isInitialized && _uiState.value.phase == BootstrapPhase.Ready && _uiState.value.state != null) {
            return
        }
        if (_uiState.value.isBootstrapping) return
        _uiState.update {
            it.copy(
                isBootstrapping = true,
                phase = if (it.state == null) BootstrapPhase.Loading else it.phase,
                errorMessage = null,
                bootstrapError = null,
            )
        }

        scope.launch {
            try {
                bridge.init(context.filesDir.absolutePath, CORE_MEMORY_LIMIT_MB)
                bridge.setCallback { rawJson ->
                    client.decodeSnapshot(rawJson)?.let { snap ->
                        scope.launch { applySnapshotIfChanged(snap) }
                    }
                }
                val ver = client.getVersion()
                val snap = client.fetchState()
                reconcileStartupPreferences(snap.account.bound)
                isInitialized = true
                clientLogs.append("info", "Ready (core ${ver.coreVersion}, mode ${ver.kernelMode})")
                _uiState.update {
                    it.copy(
                        versionInfo = ver,
                        state = snap,
                        phase = BootstrapPhase.Ready,
                        isBootstrapping = false,
                        autoConnectOnBoot = prefs.isAutoConnectOnBootEnabled(snap.account.bound),
                    )
                }
                ChakaTileService.requestListening(context)
                startPolling()
                maybeClaimAnnouncement()
                if (snap.update?.autoCheck != false) {
                    checkForUpdates(force = false)
                }
            } catch (err: Exception) {
                clientLogs.append("error", "Bootstrap failed: ${err.message}")
                _uiState.update {
                    it.copy(
                        isBootstrapping = false,
                        errorMessage = err.message,
                        bootstrapError = err.message,
                        phase = if (it.state == null) BootstrapPhase.Failed else it.phase,
                    )
                }
            }
        }
    }

    fun refreshStateFromCore() {
        scope.launch {
            runCatching { client.fetchState() }.onSuccess { applySnapshotIfChanged(it) }
        }
    }

    fun reportVpnError(message: String) {
        clientLogs.append("error", "VPN error: $message")
        _uiState.update { it.copy(errorMessage = message, isBusy = false) }
    }

    fun setLanguage(lang: AppLanguage) {
        prefs.language = lang
        _uiState.update { it.copy(language = lang) }
        ChakaTileService.requestListening(context)
    }

    fun setAutoConnectOnBoot(enabled: Boolean) {
        prefs.autoConnectOnBoot = enabled
        _uiState.update { it.copy(autoConnectOnBoot = enabled) }
    }

    fun setAutoInstallUpdates(enabled: Boolean) {
        prefs.autoInstallUpdates = enabled
        _uiState.update { it.copy(autoInstallUpdates = enabled) }
    }

    fun setSelectedSettingsTab(tab: SettingsTabId) {
        _uiState.update { it.copy(selectedSettingsTab = tab) }
    }

    fun dismissError() {
        lastRetryAction = null
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun retryLastAction() {
        lastRetryAction?.invoke()
    }

    fun dismissOptionalUpdate() {
        val info = _uiState.value.state?.update ?: return
        if (info.status == ProtocolV1.UPDATE_AVAILABLE && !info.latestVersion.isNullOrBlank()) {
            prefs.dismissedUpdateVersion = info.latestVersion
            _uiState.update { it.copy(dismissedUpdateVersion = info.latestVersion) }
        }
    }

    fun maybeClaimAnnouncement() {
        val current = _uiState.value
        val pending = current.pendingAnnouncement ?: return
        if (current.activeAnnouncement?.id == pending.id) return
        _uiState.update { it.copy(activeAnnouncement = pending) }
    }

    fun dismissAnnouncement(ann: AnnouncementInfo) {
        if (ann.once) {
            prefs.markAnnouncementDismissed(ann.id)
        }
        _uiState.update { cur ->
            cur.copy(
                sessionDismissedAnnouncements = cur.sessionDismissedAnnouncements + ann.id,
                dismissedAnnouncements = if (ann.once) cur.dismissedAnnouncements + ann.id else cur.dismissedAnnouncements,
                activeAnnouncement = if (cur.activeAnnouncement?.id == ann.id) null else cur.activeAnnouncement,
            )
        }
    }

    fun bindAccount(input: String, onSuccess: (() -> Unit)? = null) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        runAction(retry = { bindAccount(trimmed, onSuccess) }) {
            val snap = client.bindAccount(trimmed)
            if (snap.account.bound) {
                prefs.enablePostSignInDefaultsIfUnset()
            }
            _uiState.update {
                it.copy(
                    state = snap,
                    autoConnectOnBoot = prefs.isAutoConnectOnBootEnabled(snap.account.bound),
                )
            }
            ChakaTileService.requestListening(context)
            maybeClaimAnnouncement()
            onSuccess?.invoke()
        }
    }

    fun handleOpenUrl(raw: String) {
        val s = raw.trim()
        if (s.startsWith("chaka://auth", ignoreCase = true) ||
            s.startsWith("asumi://bind", ignoreCase = true)
        ) {
            bindAccount(s)
        }
    }

    fun refreshAccount(): Unit = runAction(retry = ::refreshAccount) {
        val snap = client.refreshAccount()
        applySnapshotIfChanged(snap)
        maybeClaimAnnouncement()
    }

    fun unbindAccount() = runAction {
        if (_uiState.value.isConnected) {
            ChakaVpnService.startDisconnect(context)
        }
        val snap = client.unbindAccount()
        _uiState.update {
            it.copy(
                state = snap,
                delays = emptyMap(),
                lastDiag = null,
                autoConnectOnBoot = prefs.isAutoConnectOnBootEnabled(false),
            )
        }
        ChakaTileService.requestListening(context)
    }

    fun connectVpn() {
        _uiState.update { it.copy(errorMessage = null) }
        ChakaVpnService.startConnect(context)
    }

    fun disconnectVpn() {
        _uiState.update { it.copy(errorMessage = null) }
        ChakaVpnService.startDisconnect(context)
    }

    fun setMode(mode: String): Unit = runAction(retry = { setMode(mode) }) {
        val snap = client.setMode(mode = mode)
        applySnapshotIfChanged(snap)
    }

    fun selectNode(nodeName: String): Unit = runAction(retry = { selectNode(nodeName) }) {
        val snap = client.selectNode(nodeName)
        applySnapshotIfChanged(snap)
    }

    fun testDelays() {
        val cur = _uiState.value
        if (cur.isTestingDelays || !cur.isConnected) return
        _uiState.update { it.copy(isTestingDelays = true) }
        scope.launch {
            try {
                val report = client.testDelays()
                _uiState.update { it.copy(delays = report.delays) }
            } catch (err: Exception) {
                _uiState.update { it.copy(errorMessage = err.message) }
            } finally {
                _uiState.update { it.copy(isTestingDelays = false) }
            }
        }
    }

    fun addEmbeddedTailnet(params: AddEmbeddedTailnetParams, onDone: (Boolean) -> Unit) {
        if (_uiState.value.isBusy) {
            onDone(false)
            return
        }
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        scope.launch {
            try {
                client.addEmbeddedTailnet(params)
                val snap = client.fetchState()
                applySnapshotIfChanged(snap)
                onDone(true)
            } catch (err: Exception) {
                _uiState.update { it.copy(errorMessage = err.message) }
                onDone(false)
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun startTailnetLogin(params: StartTailnetLoginParams, onStarted: (TailnetProfile?) -> Unit) {
        if (_uiState.value.isBusy) {
            onStarted(null)
            return
        }
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        scope.launch {
            try {
                val prof = client.startTailnetLogin(params)
                runCatching { client.fetchState() }.onSuccess { applySnapshotIfChanged(it) }
                prof.authUrl?.takeIf { it.isNotBlank() }?.let { authUrl ->
                    AndroidPlatform.openCustomTab(context, authUrl)
                }
                onStarted(prof)
            } catch (err: Exception) {
                _uiState.update { it.copy(errorMessage = err.message) }
                onStarted(null)
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun cancelTailnetLogin(id: String) {
        scope.launch {
            runCatching { client.cancelTailnetLogin(id) }
                .onSuccess { applySnapshotIfChanged(it) }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message) } }
        }
    }

    fun removeTailnet(id: String) = runAction {
        client.removeTailnet(id)
        val snap = client.fetchState()
        applySnapshotIfChanged(snap)
    }

    fun switchTailnet(id: String?): Unit = runAction(retry = { switchTailnet(id) }) {
        val snap = if (id == null) client.disconnectTailnet() else client.switchTailnet(id)
        applySnapshotIfChanged(snap)
        ChakaTileService.requestListening(context)
    }

    fun runDiag(): Unit = runAction(retry = ::runDiag) {
        val result = client.runDiag()
        _uiState.update { it.copy(lastDiag = result) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        _uiState.update { it.copy(updateError = null) }
        scope.launch {
            try {
                client.setUpdateConfig(SetUpdateConfigParams(autoCheck = enabled))
                val snap = client.fetchState()
                applySnapshotIfChanged(snap)
            } catch (err: Exception) {
                _uiState.update { it.copy(updateError = err.message) }
            }
        }
    }

    fun checkForUpdates(force: Boolean = true) {
        if (_uiState.value.isCheckingUpdate) return
        _uiState.update { it.copy(isCheckingUpdate = true, updateError = null) }
        scope.launch {
            try {
                val platform = AppUpdaterCore.platformTokenForAbis(Build.SUPPORTED_ABIS.toList())
                client.checkUpdate(
                    CheckUpdateParams(
                        currentVersion = _uiState.value.appVersion,
                        platform = platform,
                        force = force,
                    ),
                )
                val snap = client.fetchState()
                applySnapshotIfChanged(snap)
                maybeAutoStageUpdate(snap.update)
            } catch (err: Exception) {
                if (force) _uiState.update { it.copy(updateError = err.message) }
            } finally {
                _uiState.update { it.copy(isCheckingUpdate = false) }
            }
        }
    }

    fun installOrApplyAppUpdate() {
        val cur = _uiState.value
        val phase = cur.updatePhase
        if (phase.stage == AppUpdateStage.ReadyToInstall && !phase.apkPath.isNullOrBlank()) {
            triggerApkInstall(File(phase.apkPath))
            return
        }
        if (phase.isTransferring) return
        val info = cur.state?.update ?: return
        if (AppUpdaterCore.canInteractiveInstall(info)) {
            stageAppUpdate(info, autoInstall = true)
        } else {
            AndroidPlatform.openCustomTab(context, info.actionUrl)
        }
    }

    private fun maybeAutoStageUpdate(info: UpdateInfo?) {
        val cur = _uiState.value
        if (!cur.autoInstallUpdates || info == null) return
        if (info.status != ProtocolV1.UPDATE_AVAILABLE && info.status != ProtocolV1.UPDATE_REQUIRED) return
        val ver = info.latestVersion?.takeIf { it.isNotBlank() } ?: return
        if (autoStagedVersion == ver || !AppUpdaterCore.canAutoStage(info)) return
        if (cur.updatePhase.isTransferring) return
        if (cur.updatePhase.stage == AppUpdateStage.ReadyToInstall && cur.updatePhase.version == ver) return
        stageAppUpdate(info, autoInstall = false)
    }

    private fun stageAppUpdate(info: UpdateInfo, autoInstall: Boolean) {
        updateStageJob?.cancel()
        val targetVersion = info.latestVersion ?: info.displayLatestVersion
        _uiState.update {
            it.copy(
                updateError = null,
                updatePhase = AppUpdatePhase(AppUpdateStage.Downloading, 0.0, targetVersion),
            )
        }
        updateStageJob = scope.launch {
            try {
                val apkFile = updater.downloadAndVerify(
                    info = info,
                    useLocalProxy = _uiState.value.isConnected,
                    requireSha256 = !autoInstall,
                    onProgress = { frac ->
                        scope.launch {
                            _uiState.update { cur ->
                                if (cur.updatePhase.stage == AppUpdateStage.Downloading) {
                                    cur.copy(updatePhase = AppUpdatePhase(AppUpdateStage.Downloading, frac, targetVersion))
                                } else {
                                    cur
                                }
                            }
                        }
                    },
                    onVerifying = {
                        scope.launch {
                            _uiState.update { cur ->
                                cur.copy(updatePhase = AppUpdatePhase(AppUpdateStage.Verifying, 1.0, targetVersion))
                            }
                        }
                    },
                )
                autoStagedVersion = targetVersion
                _uiState.update {
                    it.copy(
                        updatePhase = AppUpdatePhase(
                            stage = AppUpdateStage.ReadyToInstall,
                            progress = 1.0,
                            version = targetVersion,
                            apkPath = apkFile.absolutePath,
                        ),
                    )
                }
                if (autoInstall) {
                    triggerApkInstall(apkFile)
                }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        updatePhase = AppUpdatePhase(AppUpdateStage.Failed, error = err.message),
                        updateError = if (autoInstall) err.message else it.updateError,
                    )
                }
            }
        }
    }

    private fun triggerApkInstall(apkFile: File) {
        try {
            updater.installApk(apkFile)
        } catch (_: InstallPermissionRequiredException) {
            _uiState.update {
                it.copy(updateError = it.l10n.text(xyz.asumi.chaka.core.L10nKey.InstallPermissionNeeded))
            }
        } catch (err: Exception) {
            _uiState.update { it.copy(updateError = err.message) }
        }
    }

    private fun reconcileStartupPreferences(isBound: Boolean) {
        if (isBound) {
            prefs.enablePostSignInDefaultsIfUnset()
        }
    }

    private fun applySnapshotIfChanged(snap: StateSnapshot) {
        val cur = _uiState.value
        val prevBound = cur.isBound
        val prevConnected = cur.isConnected
        if (cur.state?.isSemanticallyEqual(snap) == true) return
        if (!prevBound && snap.account.bound) {
            prefs.enablePostSignInDefaultsIfUnset()
        }
        _uiState.update {
            it.copy(
                state = snap,
                autoConnectOnBoot = prefs.isAutoConnectOnBootEnabled(snap.account.bound),
            )
        }
        if (prevConnected != snap.connected) {
            ChakaTileService.requestListening(context)
        }
        maybeClaimAnnouncement()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (true) {
                val interval = if (_uiState.value.hasPendingTailnetAuth) 1500L else 5000L
                delay(interval)
                runCatching { client.fetchState() }.onSuccess { applySnapshotIfChanged(it) }
            }
        }
    }

    private fun runAction(retry: (() -> Unit)? = null, block: suspend () -> Unit) {
        if (_uiState.value.isBusy) return
        lastRetryAction = null
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        scope.launch {
            try {
                block()
            } catch (err: Exception) {
                clientLogs.append("error", err.message ?: err.javaClass.simpleName)
                lastRetryAction = retry
                _uiState.update { it.copy(errorMessage = err.message) }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    suspend fun tailLogs(afterSeq: Long, limit: Int = 200): LogsResult? =
        runCatching { client.tailLogs(afterSeq = afterSeq, limit = limit) }.getOrNull()

    suspend fun clearAllLogs() {
        clientLogs.clear()
        runCatching { client.clearLogs() }
            .onFailure { err -> clientLogs.append("warn", "Clear core logs failed: ${err.message}") }
    }

    suspend fun setCoreLogLevel(level: String): String? =
        runCatching {
            val res = client.setLogLevel(level)
            clientLogs.append("info", "Core log level set to ${res.logLevel}")
            res.logLevel
        }.onFailure { err ->
            clientLogs.append("error", "Set core log level failed: ${err.message}")
        }.getOrNull()

    fun resetCoreLogLevelInBackground(level: String = "warn") {
        scope.launch {
            runCatching { client.setLogLevel(level) }
        }
    }

    companion object {
        private const val CORE_MEMORY_LIMIT_MB = 128L
    }
}
