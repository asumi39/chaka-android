package xyz.asumi.chaka

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.state.BootstrapPhase
import xyz.asumi.chaka.ui.screens.AddTailnetSheet
import xyz.asumi.chaka.ui.screens.AnnouncementDialog
import xyz.asumi.chaka.ui.screens.BootstrapScreen
import xyz.asumi.chaka.ui.screens.DashboardScreen
import xyz.asumi.chaka.ui.screens.DebugConsoleSheet
import xyz.asumi.chaka.ui.screens.SettingsSheet
import xyz.asumi.chaka.ui.screens.SignInScreen
import xyz.asumi.chaka.ui.theme.ChakaObsidianTheme

class MainActivity : ComponentActivity() {
    private val appStore by lazy { (application as ChakaApplication).store }

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            appStore.connectVpn()
        } else {
            val l10n = appStore.uiState.value.l10n
            appStore.reportVpnError(l10n.text(L10nKey.VpnPermissionDenied))
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        // Proceed with VPN connect regardless; foreground service still functions without POST_NOTIFICATIONS.
        startVpnAfterChecks()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        appStore.start()
        handleIncomingIntent(intent)

        setContent {
            ChakaObsidianTheme {
                val uiState by appStore.uiState.collectAsState()
                var showSettings by remember { mutableStateOf(false) }
                var showAddTailnet by remember { mutableStateOf(false) }
                var showDebugConsole by remember { mutableStateOf(false) }

                when (uiState.phase) {
                    BootstrapPhase.Loading -> BootstrapScreen(
                        l10n = uiState.l10n,
                        isFailed = false,
                        errorMessage = null,
                        onRetry = { appStore.start(force = true) },
                    )
                    BootstrapPhase.Failed -> BootstrapScreen(
                        l10n = uiState.l10n,
                        isFailed = true,
                        errorMessage = uiState.bootstrapError,
                        onRetry = { appStore.start(force = true) },
                    )
                    BootstrapPhase.Ready -> {
                        if (!uiState.isBound) {
                            SignInScreen(
                                uiState = uiState,
                                onBind = { input -> appStore.bindAccount(input) },
                                onDismissError = { appStore.dismissError() },
                                onRetryError = { appStore.retryLastAction() },
                                canRetryError = appStore.hasRetryAction,
                                onOpenSettings = { showSettings = true },
                                onInstallOrOpenUpdate = { appStore.installOrApplyAppUpdate() },
                                onDismissUpdate = { appStore.dismissOptionalUpdate() },
                            )
                        } else {
                            DashboardScreen(
                                uiState = uiState,
                                canRetryError = appStore.hasRetryAction,
                                onToggleConnect = {
                                    if (uiState.isConnected) {
                                        appStore.disconnectVpn()
                                    } else {
                                        requestConnectVpn()
                                    }
                                },
                                onSelectNode = { appStore.selectNode(it) },
                                onTestDelays = { appStore.testDelays() },
                                onRefreshAccount = { appStore.refreshAccount() },
                                onSetMode = { appStore.setMode(it) },
                                onSwitchTailnet = { appStore.switchTailnet(it) },
                                onRemoveTailnet = { appStore.removeTailnet(it) },
                                onOpenAddTailnet = { showAddTailnet = true },
                                onOpenSettings = { showSettings = true },
                                onRetryError = { appStore.retryLastAction() },
                                onDismissError = { appStore.dismissError() },
                                onInstallOrOpenUpdate = { appStore.installOrApplyAppUpdate() },
                                onDismissUpdate = { appStore.dismissOptionalUpdate() },
                            )
                        }

                        if (showSettings) {
                            SettingsSheet(
                                uiState = uiState,
                                onDismiss = { showSettings = false },
                                onSelectTab = { appStore.setSelectedSettingsTab(it) },
                                onSetLanguage = { appStore.setLanguage(it) },
                                onSetAutoConnectOnBoot = { appStore.setAutoConnectOnBoot(it) },
                                onRunDiag = { appStore.runDiag() },
                                onOpenAddTailnet = {
                                    showSettings = false
                                    showAddTailnet = true
                                },
                                onRemoveTailnet = { appStore.removeTailnet(it) },
                                onSetAutoCheckUpdates = { appStore.setAutoCheckUpdates(it) },
                                onSetAutoInstallUpdates = { appStore.setAutoInstallUpdates(it) },
                                onCheckForUpdates = { appStore.checkForUpdates(force = true) },
                                onInstallOrOpenUpdate = { appStore.installOrApplyAppUpdate() },
                                onSignOut = { appStore.unbindAccount() },
                                onOpenDebugConsole = {
                                    showSettings = false
                                    showDebugConsole = true
                                },
                            )
                        }

                        if (showDebugConsole) {
                            DebugConsoleSheet(
                                uiState = uiState,
                                onSnapshotClientLogs = { appStore.clientLogs.snapshot() },
                                onTailLogs = { afterSeq, limit -> appStore.tailLogs(afterSeq, limit) },
                                onClearAllLogs = { appStore.clearAllLogs() },
                                onSetCoreLogLevel = { level -> appStore.setCoreLogLevel(level) },
                                onResetCoreLogLevel = { appStore.resetCoreLogLevelInBackground() },
                                onDismiss = { showDebugConsole = false },
                            )
                        }

                        if (showAddTailnet) {
                            AddTailnetSheet(
                                uiState = uiState,
                                onDismiss = { showAddTailnet = false },
                                onStartOAuth = { params, cb -> appStore.startTailnetLogin(params, cb) },
                                onAddWithAuthKey = { params, cb -> appStore.addEmbeddedTailnet(params, cb) },
                                onCancelOAuth = { appStore.cancelTailnetLogin(it) },
                            )
                        }

                        uiState.activeAnnouncement?.let { ann ->
                            AnnouncementDialog(
                                announcement = ann,
                                appVersion = uiState.appVersion,
                                locale = uiState.locale,
                                l10n = uiState.l10n,
                                onDeepLink = { url -> appStore.handleOpenUrl(url) },
                                onDismiss = { appStore.dismissAnnouncement(ann) },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        appStore.refreshStateFromCore()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.dataString ?: return
        if (data.isNotBlank()) {
            appStore.handleOpenUrl(data)
        }
    }

    private fun requestConnectVpn() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        startVpnAfterChecks()
    }

    private fun startVpnAfterChecks() {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            appStore.connectVpn()
        }
    }
}
