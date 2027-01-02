package xyz.asumi.chaka.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.asumi.chaka.core.AppLanguage
import xyz.asumi.chaka.core.AppUpdateStage
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.protocol.SettingsTabId
import xyz.asumi.chaka.protocol.TailnetProfile
import xyz.asumi.chaka.state.AppUiState
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    uiState: AppUiState,
    onDismiss: () -> Unit,
    onSelectTab: (SettingsTabId) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetAutoConnectOnBoot: (Boolean) -> Unit,
    onRunDiag: () -> Unit,
    onOpenAddTailnet: () -> Unit,
    onRemoveTailnet: (String) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onSetAutoInstallUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onInstallOrOpenUpdate: () -> Unit,
    onSignOut: () -> Unit,
    onOpenDebugConsole: () -> Unit = {},
) {
    val l10n = uiState.l10n
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmSignOut by remember { mutableStateOf(false) }
    var tailnetToRemove by remember { mutableStateOf<TailnetProfile?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChakaTheme.Canvas,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ChakaTheme.PageMargin, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(l10n.text(L10nKey.Settings), style = ChakaType.Title)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = l10n.text(L10nKey.Done),
                        tint = ChakaTheme.Muted,
                    )
                }
            }

            // 4-tab bar matching macOS/Windows
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ChakaTheme.RadiusControl))
                    .background(ChakaTheme.Surface)
                    .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusControl))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf(
                    SettingsTabId.General to L10nKey.SettingsTabGeneral,
                    SettingsTabId.Network to L10nKey.SettingsTabNetwork,
                    SettingsTabId.Updates to L10nKey.SettingsTabUpdates,
                    SettingsTabId.Account to L10nKey.SettingsTabAccount,
                ).forEach { (tab, labelKey) ->
                    val active = uiState.selectedSettingsTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
                            .background(if (active) ChakaTheme.SurfaceHover else Color.Transparent)
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = l10n.text(labelKey),
                                color = if (active) ChakaTheme.Porcelain else ChakaTheme.Faint,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                            )
                            if (tab == SettingsTabId.Updates && uiState.hasUpdateAttention) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (uiState.updateInfo?.status == ProtocolV1.UPDATE_REQUIRED) ChakaTheme.Warning
                                            else ChakaTheme.CobaltBright,
                                        ),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (uiState.selectedSettingsTab) {
                    SettingsTabId.General -> GeneralTab(
                        uiState = uiState,
                        onSetLanguage = onSetLanguage,
                        onSetAutoConnectOnBoot = onSetAutoConnectOnBoot,
                    )
                    SettingsTabId.Network -> NetworkTab(
                        uiState = uiState,
                        onRunDiag = onRunDiag,
                        onOpenAddTailnet = onOpenAddTailnet,
                        onRequestRemoveTailnet = { tailnetToRemove = it },
                    )
                    SettingsTabId.Updates -> UpdatesTab(
                        uiState = uiState,
                        onSetAutoCheckUpdates = onSetAutoCheckUpdates,
                        onSetAutoInstallUpdates = onSetAutoInstallUpdates,
                        onCheckForUpdates = onCheckForUpdates,
                        onInstallOrOpenUpdate = onInstallOrOpenUpdate,
                        onOpenDebugConsole = onOpenDebugConsole,
                    )
                    SettingsTabId.Account -> AccountTab(
                        uiState = uiState,
                        onDismissToSignIn = onDismiss,
                        onRequestSignOut = { confirmSignOut = true },
                    )
                }
            }
        }
    }

    if (confirmSignOut) {
        val accountLabel = uiState.state?.account?.displayName ?: "Chaka"
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = ChakaTheme.Surface,
            titleContentColor = ChakaTheme.Porcelain,
            textContentColor = ChakaTheme.Muted,
            title = { Text(l10n.format(L10nKey.SignOutConfirmTitle, accountLabel)) },
            text = { Text(l10n.text(L10nKey.SignOutConfirmBody)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                        onDismiss()
                    },
                ) {
                    Text(l10n.text(L10nKey.SignOut), color = ChakaTheme.Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text(l10n.text(L10nKey.Cancel), color = ChakaTheme.Muted)
                }
            },
        )
    }

    tailnetToRemove?.let { profile ->
        AlertDialog(
            onDismissRequest = { tailnetToRemove = null },
            containerColor = ChakaTheme.Surface,
            titleContentColor = ChakaTheme.Porcelain,
            textContentColor = ChakaTheme.Muted,
            title = { Text(l10n.format(L10nKey.RemoveTailnetConfirmTitle, profile.name)) },
            text = { Text(l10n.text(L10nKey.RemoveTailnetConfirmBody)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        tailnetToRemove = null
                        onRemoveTailnet(profile.id)
                    },
                ) {
                    Text(l10n.text(L10nKey.Remove), color = ChakaTheme.Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { tailnetToRemove = null }) {
                    Text(l10n.text(L10nKey.Cancel), color = ChakaTheme.Muted)
                }
            },
        )
    }
}

@Composable
private fun GeneralTab(
    uiState: AppUiState,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetAutoConnectOnBoot: (Boolean) -> Unit,
) {
    val l10n = uiState.l10n
    SettingsCard(title = l10n.text(L10nKey.Language)) {
        AppLanguage.entries.forEachIndexed { idx, lang ->
            if (idx > 0) HorizontalDivider(color = ChakaTheme.Hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSetLanguage(lang) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = lang.nativeLabel(uiState.locale),
                    style = ChakaType.Body,
                    modifier = Modifier.weight(1f),
                )
                if (uiState.language == lang) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = ChakaTheme.CobaltBright,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }

    SettingsCard(title = l10n.text(L10nKey.StartupSection)) {
        SettingsSwitchRow(
            title = l10n.text(L10nKey.AutoConnectOnBoot),
            subtitle = l10n.text(L10nKey.AutoConnectOnBootSubtitle),
            checked = uiState.autoConnectOnBoot,
            onCheckedChange = onSetAutoConnectOnBoot,
        )
    }
}

@Composable
private fun NetworkTab(
    uiState: AppUiState,
    onRunDiag: () -> Unit,
    onOpenAddTailnet: () -> Unit,
    onRequestRemoveTailnet: (TailnetProfile) -> Unit,
) {
    val context = LocalContext.current
    val l10n = uiState.l10n
    val diag = uiState.lastDiag
    val tailnets = uiState.state?.tailnets.orEmpty()

    SettingsCard(title = l10n.text(L10nKey.ConnectionCheck)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (diag == null) {
                    Text(l10n.text(L10nKey.AllAppRouting), style = ChakaType.Body)
                } else if (diag.ok) {
                    Text(
                        text = listOfNotNull(diag.clientIp, diag.geo).joinToString(" · ").ifEmpty { l10n.text(L10nKey.Connected) },
                        style = ChakaType.BodyStrong.copy(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = "${diag.rttMs} ms · ${if (diag.isExitIp) l10n.text(L10nKey.Vpn) else l10n.text(L10nKey.Direct)}",
                        style = ChakaType.Caption.copy(
                            color = ChakaTheme.latencyColor(diag.rttMs.toInt()),
                            fontFeatureSettings = "tnum",
                        ),
                    )
                } else {
                    Text(
                        text = diag.errorMessage ?: l10n.text(L10nKey.CheckFailed),
                        style = ChakaType.Caption.copy(color = ChakaTheme.Danger),
                    )
                }
            }
            if (!diag?.clientIp.isNullOrBlank()) {
                IconButton(
                    onClick = { AndroidPlatform.copyToClipboard(context, "IP", diag!!.clientIp!!) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = l10n.text(L10nKey.CopyIP),
                        tint = ChakaTheme.Muted,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            OutlinedButton(
                onClick = onRunDiag,
                enabled = !uiState.isBusy,
                shape = RoundedCornerShape(ChakaTheme.RadiusInner),
            ) {
                Text(l10n.text(L10nKey.Check), fontSize = 12.sp, color = ChakaTheme.Porcelain)
            }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { AndroidPlatform.openSystemVpnSettings(context) }) {
            Text(l10n.text(L10nKey.VpnSettings), color = ChakaTheme.CobaltBright, fontSize = 12.sp)
        }
    }

    SettingsCard(title = l10n.text(L10nKey.ManageTailnets)) {
        if (tailnets.isEmpty()) {
            Text(l10n.text(L10nKey.TailnetEmptySettings), style = ChakaType.Caption)
        } else {
            tailnets.forEachIndexed { idx, prof ->
                if (idx > 0) HorizontalDivider(color = ChakaTheme.Hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prof.name, style = ChakaType.BodyStrong)
                        val sub = prof.ips?.firstOrNull()?.takeIf { it.isNotBlank() } ?: prof.status.orEmpty()
                        if (sub.isNotEmpty()) {
                            Text(sub, style = ChakaType.Caption.copy(fontFeatureSettings = "tnum"))
                        }
                    }
                    IconButton(
                        onClick = { onRequestRemoveTailnet(prof) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = l10n.text(L10nKey.Remove),
                            tint = ChakaTheme.Danger,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onOpenAddTailnet,
            shape = RoundedCornerShape(ChakaTheme.RadiusInner),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = ChakaTheme.CobaltBright, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(l10n.text(L10nKey.AddTailnetTitle), color = ChakaTheme.Porcelain, fontSize = 12.5.sp)
        }
    }
}

@Composable
private fun UpdatesTab(
    uiState: AppUiState,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onSetAutoInstallUpdates: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onInstallOrOpenUpdate: () -> Unit,
    onOpenDebugConsole: () -> Unit = {},
) {
    val context = LocalContext.current
    val l10n = uiState.l10n
    val info = uiState.updateInfo
    val versionTaps = remember { mutableListOf<Long>() }
    val statusText = when (info?.status) {
        ProtocolV1.UPDATE_UP_TO_DATE -> l10n.text(L10nKey.UpToDate)
        ProtocolV1.UPDATE_AVAILABLE -> l10n.format(L10nKey.UpdateAvailableBadge, info.displayLatestVersion)
        ProtocolV1.UPDATE_REQUIRED -> l10n.format(L10nKey.UpdateRequiredBadge, info.displayMinVersion.ifEmpty { info.displayLatestVersion })
        ProtocolV1.UPDATE_ERROR -> info.error ?: l10n.text(L10nKey.CheckFailed)
        else -> l10n.text(L10nKey.UpdateNotConfigured)
    }

    SettingsCard(title = l10n.text(L10nKey.SoftwareUpdate)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) {
                    val now = System.currentTimeMillis()
                    versionTaps.removeAll { now - it > 3000L }
                    versionTaps.add(now)
                    if (versionTaps.size >= 5) {
                        versionTaps.clear()
                        onOpenDebugConsole()
                    }
                },
        ) {
            KeyValueRow(l10n.text(L10nKey.AppVersionLabel), "v${uiState.appVersion}")
        }
        HorizontalDivider(color = ChakaTheme.Hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = statusText,
                style = ChakaType.Caption.copy(
                    color = when (info?.status) {
                        ProtocolV1.UPDATE_REQUIRED -> ChakaTheme.Warning
                        ProtocolV1.UPDATE_AVAILABLE -> ChakaTheme.CobaltBright
                        ProtocolV1.UPDATE_UP_TO_DATE -> ChakaTheme.Positive
                        ProtocolV1.UPDATE_ERROR -> ChakaTheme.Danger
                        else -> ChakaTheme.Muted
                    },
                ),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onCheckForUpdates,
                enabled = !uiState.isCheckingUpdate && !uiState.updatePhase.isTransferring,
                shape = RoundedCornerShape(ChakaTheme.RadiusInner),
            ) {
                if (uiState.isCheckingUpdate) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp, color = ChakaTheme.CobaltBright)
                } else {
                    Text(l10n.text(L10nKey.CheckForUpdates), color = ChakaTheme.Porcelain, fontSize = 12.sp)
                }
            }
        }

        if (uiState.updatePhase.isTransferring) {
            val pct = "${(uiState.updatePhase.progress * 100.0).roundToInt().coerceIn(0, 100)}%"
            LinearProgressIndicator(
                progress = {
                    if (uiState.updatePhase.stage == AppUpdateStage.Verifying) 1f
                    else uiState.updatePhase.progress.toFloat().coerceIn(0f, 1f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = ChakaTheme.CobaltBright,
                trackColor = ChakaTheme.HairlineStrong,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (uiState.updatePhase.stage == AppUpdateStage.Verifying) {
                    l10n.text(L10nKey.VerifyingUpdate)
                } else {
                    l10n.format(L10nKey.DownloadingUpdate, pct)
                },
                style = ChakaType.Caption.copy(fontFeatureSettings = "tnum"),
            )
        } else if (uiState.hasUpdateAttention || uiState.updatePhase.stage == AppUpdateStage.ReadyToInstall) {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onInstallOrOpenUpdate,
                shape = RoundedCornerShape(ChakaTheme.RadiusInner),
                colors = ButtonDefaults.buttonColors(containerColor = ChakaTheme.Cobalt, contentColor = ChakaTheme.Porcelain),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when {
                        uiState.updatePhase.stage == AppUpdateStage.ReadyToInstall -> l10n.text(L10nKey.InstallUpdate)
                        uiState.canSelfUpdateCurrentOffer -> l10n.text(L10nKey.UpdateNow)
                        else -> l10n.text(L10nKey.DownloadUpdate)
                    },
                )
            }
        }

        info?.notesUrl?.takeIf { it.isNotBlank() }?.let { notesUrl ->
            TextButton(onClick = { AndroidPlatform.openCustomTab(context, notesUrl) }) {
                Text(l10n.text(L10nKey.ReleaseNotes), color = ChakaTheme.CobaltBright, fontSize = 12.sp)
            }
        }

        if (!uiState.updateError.isNullOrBlank()) {
            Text(
                text = uiState.updateError,
                style = ChakaType.Caption.copy(color = ChakaTheme.Danger),
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        HorizontalDivider(color = ChakaTheme.Hairline, modifier = Modifier.padding(vertical = 4.dp))
        SettingsSwitchRow(
            title = l10n.text(L10nKey.AutoCheckUpdates),
            subtitle = null,
            checked = info?.autoCheck ?: true,
            onCheckedChange = onSetAutoCheckUpdates,
        )
        HorizontalDivider(color = ChakaTheme.Hairline)
        SettingsSwitchRow(
            title = l10n.text(L10nKey.AutoInstallUpdates),
            subtitle = l10n.text(L10nKey.AutoInstallUpdatesSubtitle),
            checked = uiState.autoInstallUpdates,
            onCheckedChange = onSetAutoInstallUpdates,
        )
    }
}

@Composable
private fun AccountTab(
    uiState: AppUiState,
    onDismissToSignIn: () -> Unit,
    onRequestSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val l10n = uiState.l10n
    val account = uiState.state?.account
    val ver = uiState.versionInfo

    if (account?.bound != true) {
        SettingsCard(title = l10n.text(L10nKey.Account)) {
            Text(l10n.text(L10nKey.SignedOutSettingsPrompt), style = ChakaType.Caption)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onDismissToSignIn,
                shape = RoundedCornerShape(ChakaTheme.RadiusInner),
                colors = ButtonDefaults.buttonColors(containerColor = ChakaTheme.Cobalt, contentColor = ChakaTheme.Porcelain),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(l10n.text(L10nKey.OpenSignIn))
            }
        }
    } else {
        SettingsCard(title = l10n.text(L10nKey.Account)) {
            KeyValueRow(l10n.text(L10nKey.Account), account.displayName)
            account.serviceHost?.let { host ->
                HorizontalDivider(color = ChakaTheme.Hairline)
                KeyValueRow(l10n.text(L10nKey.Service), host)
            }
            account.updateIntervalSecs?.takeIf { it > 0 }?.let { secs ->
                HorizontalDivider(color = ChakaTheme.Hairline)
                val label = if (secs >= 3600) l10n.format(L10nKey.SyncEveryHours, "${secs / 3600}")
                else l10n.format(L10nKey.SyncEveryMinutes, "${maxOf(1, secs / 60)}")
                KeyValueRow(l10n.text(L10nKey.AutoSync), label)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRequestSignOut,
                shape = RoundedCornerShape(ChakaTheme.RadiusInner),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(l10n.text(L10nKey.SignOutEllipsis), color = ChakaTheme.Danger, fontSize = 12.5.sp)
            }
        }
    }

    SettingsCard(title = l10n.text(L10nKey.Details)) {
        KeyValueRow(l10n.text(L10nKey.AppVersionLabel), "v${uiState.appVersion}")
        HorizontalDivider(color = ChakaTheme.Hairline)
        KeyValueRow(l10n.text(L10nKey.Core), ver?.coreVersion?.ifEmpty { "-" } ?: "-")
        HorizontalDivider(color = ChakaTheme.Hairline)
        KeyValueRow(l10n.text(L10nKey.ProtocolLabel), ver?.protocolVersion?.ifEmpty { ProtocolV1.VERSION } ?: ProtocolV1.VERSION)
        HorizontalDivider(color = ChakaTheme.Hairline)
        KeyValueRow(l10n.text(L10nKey.Mode), uiState.state?.tunnelMode ?: ProtocolV1.TUNNEL_TUN)
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = {
                val summary = buildString {
                    appendLine("Chaka Android v${uiState.appVersion}")
                    appendLine("Core: ${ver?.coreVersion.orEmpty()}")
                    appendLine("Protocol: ${ver?.protocolVersion.orEmpty()}")
                    account?.serviceHost?.let { appendLine("Service: $it") }
                }.trim()
                AndroidPlatform.copyToClipboard(context, "Chaka Info", summary)
            },
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = ChakaTheme.CobaltBright, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(l10n.text(L10nKey.CopyInfo), color = ChakaTheme.CobaltBright, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
            .background(ChakaTheme.Surface)
            .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusCard))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = title,
            style = ChakaType.CaptionStrong.copy(color = ChakaTheme.Faint),
            modifier = Modifier.padding(bottom = 8.dp),
        )
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = ChakaType.Body)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = ChakaType.Caption)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ChakaTheme.Porcelain,
                checkedTrackColor = ChakaTheme.Cobalt,
                uncheckedThumbColor = ChakaTheme.Muted,
                uncheckedTrackColor = ChakaTheme.SurfaceHover,
                uncheckedBorderColor = ChakaTheme.HairlineStrong,
            ),
        )
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = ChakaType.Caption.copy(color = ChakaTheme.Muted))
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = ChakaType.BodyStrong.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
