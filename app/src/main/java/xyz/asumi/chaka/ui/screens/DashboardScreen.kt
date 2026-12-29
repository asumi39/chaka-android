package xyz.asumi.chaka.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.NodeGroup
import xyz.asumi.chaka.protocol.NodeItem
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.protocol.TailnetProfile
import xyz.asumi.chaka.state.AppUiState
import xyz.asumi.chaka.ui.components.ChakanaEmblem
import xyz.asumi.chaka.ui.components.DailyActivityStrip
import xyz.asumi.chaka.ui.components.PriorityBanner
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType
import java.time.Duration
import java.time.Instant
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    uiState: AppUiState,
    canRetryError: Boolean,
    onToggleConnect: () -> Unit,
    onSelectNode: (String) -> Unit,
    onTestDelays: () -> Unit,
    onRefreshAccount: () -> Unit,
    onSetMode: (String) -> Unit,
    onSwitchTailnet: (String?) -> Unit,
    onRemoveTailnet: (String) -> Unit,
    onOpenAddTailnet: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryError: () -> Unit,
    onDismissError: () -> Unit,
    onInstallOrOpenUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
) {
    val context = LocalContext.current
    val l10n = uiState.l10n
    val snap = uiState.state
    val account = snap?.account
    val quota = account?.quota
    val groups: List<NodeGroup> = snap?.groups.orEmpty()
    val tailnets: List<TailnetProfile> = snap?.tailnets.orEmpty()
    var tailnetToRemove by remember { mutableStateOf<TailnetProfile?>(null) }

    val stateAccent = ChakaTheme.stateColor(uiState.trayState)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChakaTheme.Canvas)
            .safeDrawingPadding(),
    ) {
        // 1. Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ChakaTheme.PageMargin, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChakanaEmblem(trayState = uiState.trayState, size = 24.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Chaka",
                style = ChakaType.Title.copy(fontSize = 18.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!account?.code.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
                        .background(ChakaTheme.Surface)
                        .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusInner))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = account!!.code!!,
                        style = ChakaType.Caption.copy(color = ChakaTheme.Muted, fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(36.dp),
            ) {
                Box {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = l10n.text(L10nKey.Settings),
                        tint = ChakaTheme.Muted,
                        modifier = Modifier.size(20.dp),
                    )
                    if (uiState.hasUpdateAttention) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(7.dp)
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

        // Scrollable dashboard content (Regions 2–5)
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(
                start = ChakaTheme.PageMargin,
                end = ChakaTheme.PageMargin,
                bottom = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ChakaTheme.SectionGap),
        ) {
            // 2. Priority Banner
            if (!uiState.visibleError.isNullOrBlank() || uiState.visibleUpdateBanner != null) {
                item(key = "banner") {
                    PriorityBanner(
                        l10n = l10n,
                        errorMessage = uiState.visibleError,
                        canRetryError = canRetryError,
                        onRetryError = onRetryError,
                        onDismissError = onDismissError,
                        visibleUpdate = uiState.visibleUpdateBanner,
                        updatePhase = uiState.updatePhase,
                        canSelfUpdate = uiState.canSelfUpdateCurrentOffer,
                        onInstallOrOpenUpdate = onInstallOrOpenUpdate,
                        onDismissUpdate = onDismissUpdate,
                    )
                }
            }

            // 3. Horizontal Connection Deck
            item(key = "hero") {
                HeroConnectionDeck(
                    uiState = uiState,
                    accent = stateAccent,
                    onToggleConnect = onToggleConnect,
                )
            }

            // 4. Quota + 14-Day Activity Card
            item(key = "quota") {
                QuotaActivityCard(
                    l10n = l10n,
                    usedLabel = quota?.usedLabel ?: "0 B",
                    totalLabel = if (quota == null || quota.isUnlimited) l10n.text(L10nKey.Unlimited) else quota.totalLabel,
                    percentLabel = quota?.percentLabel.orEmpty(),
                    fraction = quota?.fraction?.toFloat() ?: 0f,
                    isOverQuota = quota?.isOverQuota == true,
                    isUnlimited = quota == null || quota.isUnlimited,
                    points = account?.dailyTraffic.orEmpty(),
                    expiry = account?.expiresAt,
                    lastRefreshUnix = account?.lastRefreshUnix,
                    isBusy = uiState.isBusy,
                    tint = if (quota?.isOverQuota == true) ChakaTheme.Danger else ChakaTheme.CobaltBright,
                    onRefresh = onRefreshAccount,
                )
            }

            // 5. Smart Tailnet Chip Strip
            item(key = "tailnets") {
                TailnetStrip(
                    l10n = l10n,
                    tailnets = tailnets,
                    activeTailnetId = snap?.activeTailnetId,
                    isBusy = uiState.isBusy,
                    onSwitch = onSwitchTailnet,
                    onRequestRemove = { tailnetToRemove = it },
                    onCopyIp = { ip -> AndroidPlatform.copyToClipboard(context, "Tailnet IP", ip) },
                    onAdd = onOpenAddTailnet,
                )
            }

            // 6. Grouped Lines List
            item(key = "lines_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = l10n.text(L10nKey.Lines),
                        style = ChakaType.Label.copy(color = ChakaTheme.Muted, fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
                            .background(ChakaTheme.Surface)
                            .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusInner))
                            .clickable(enabled = uiState.isConnected && !uiState.isTestingDelays) { onTestDelays() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.isTestingDelays) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = ChakaTheme.CobaltBright,
                                    strokeWidth = 1.6.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = if (uiState.isConnected) ChakaTheme.CobaltBright else ChakaTheme.Faint,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = l10n.text(L10nKey.Ping),
                                color = if (uiState.isConnected) ChakaTheme.Porcelain else ChakaTheme.Faint,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            if (groups.isEmpty()) {
                item(key = "lines_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
                            .background(ChakaTheme.Surface)
                            .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusCard))
                            .padding(vertical = 24.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = l10n.text(L10nKey.NoLinesAvailable),
                                style = ChakaType.BodyStrong.copy(color = ChakaTheme.Muted),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = l10n.text(L10nKey.RefreshToSyncLines),
                                style = ChakaType.Caption,
                            )
                        }
                    }
                }
            } else {
                items(items = groups, key = { it.id.ifEmpty { it.label } }) { group ->
                    NodeGroupCard(
                        l10n = l10n,
                        group = group,
                        selectedNode = snap?.selectedNode.orEmpty(),
                        delays = uiState.delays,
                        onSelect = onSelectNode,
                        onCopyName = { name -> AndroidPlatform.copyToClipboard(context, "Line", name) },
                    )
                }
            }
        }

        // 7. Control Footer Bar (Smart | Global + VPN pill)
        HorizontalDivider(color = ChakaTheme.Hairline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ChakaTheme.Canvas)
                .padding(horizontal = ChakaTheme.PageMargin, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModeSegmentedControl(
                l10n = l10n,
                currentMode = snap?.mode ?: ProtocolV1.MODE_RULE,
                enabled = !uiState.isBusy,
                onSelect = onSetMode,
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
                    .background(if (uiState.isConnected) ChakaTheme.CobaltSoft else ChakaTheme.Surface)
                    .border(
                        1.dp,
                        if (uiState.isConnected) ChakaTheme.Cobalt.copy(alpha = 0.4f) else ChakaTheme.Hairline,
                        RoundedCornerShape(ChakaTheme.RadiusInner),
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (uiState.isConnected) ChakaTheme.Positive else ChakaTheme.Faint),
                )
                Text(
                    text = l10n.text(L10nKey.Vpn),
                    color = if (uiState.isConnected) ChakaTheme.CobaltBright else ChakaTheme.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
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
private fun HeroConnectionDeck(
    uiState: AppUiState,
    accent: Color,
    onToggleConnect: () -> Unit,
) {
    val l10n = uiState.l10n
    val isConnected = uiState.isConnected
    val activeNode = uiState.state?.selectedNodeItem
    val activeDelay = uiState.activeLineDelay
    val statusText = when {
        uiState.isBusy && !isConnected -> l10n.text(L10nKey.Connecting)
        isConnected -> l10n.text(L10nKey.Connected)
        else -> l10n.text(L10nKey.Disconnected)
    }
    val subText = if (isConnected && activeNode != null) {
        val flag = activeNode.flagEmoji?.let { "$it " }.orEmpty()
        "$flag${activeNode.displayTitle}"
    } else if (isConnected) {
        l10n.text(L10nKey.Protected)
    } else {
        l10n.text(L10nKey.TapToConnect)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
            .background(ChakaTheme.Surface)
            .border(
                1.dp,
                if (isConnected) accent.copy(alpha = 0.35f) else ChakaTheme.Hairline,
                RoundedCornerShape(ChakaTheme.RadiusCard),
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChakanaEmblem(trayState = uiState.trayState, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isConnected) accent else ChakaTheme.Faint),
                )
                Text(
                    text = statusText,
                    style = ChakaType.Headline.copy(color = if (isConnected) ChakaTheme.Porcelain else ChakaTheme.Muted),
                    maxLines = 1,
                )
                if (isConnected && activeDelay != null) {
                    val delayLabel = if (activeDelay < 0) l10n.text(L10nKey.Timeout) else "$activeDelay ms"
                    Text(
                        text = delayLabel,
                        style = ChakaType.CaptionStrong.copy(
                            color = ChakaTheme.latencyColor(activeDelay),
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
            Text(
                text = subText,
                style = ChakaType.Caption.copy(color = if (isConnected) ChakaTheme.Muted else ChakaTheme.Faint),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(ChakaTheme.RadiusControl))
                .background(if (isConnected) ChakaTheme.SurfaceHover else ChakaTheme.Cobalt)
                .border(
                    1.dp,
                    if (isConnected) ChakaTheme.HairlineStrong else ChakaTheme.CobaltBright.copy(alpha = 0.5f),
                    RoundedCornerShape(ChakaTheme.RadiusControl),
                )
                .clickable(enabled = !uiState.isBusy, onClick = onToggleConnect)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (uiState.isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = ChakaTheme.Porcelain,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = if (isConnected) l10n.text(L10nKey.Disconnect) else l10n.text(L10nKey.Connect),
                    color = ChakaTheme.Porcelain,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun QuotaActivityCard(
    l10n: L10n,
    usedLabel: String,
    totalLabel: String,
    percentLabel: String,
    fraction: Float,
    isOverQuota: Boolean,
    isUnlimited: Boolean,
    points: List<xyz.asumi.chaka.protocol.DailyTrafficPoint>,
    expiry: String?,
    lastRefreshUnix: Long?,
    isBusy: Boolean,
    tint: Color,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
            .background(ChakaTheme.Surface)
            .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusCard))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = usedLabel,
                style = ChakaType.TabularMetric,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "/ $totalLabel",
                style = ChakaType.TabularSmall.copy(color = ChakaTheme.Faint),
            )
            if (percentLabel.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = percentLabel,
                    style = ChakaType.CaptionStrong.copy(
                        color = if (isOverQuota) ChakaTheme.Danger else ChakaTheme.CobaltBright,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            Spacer(Modifier.weight(1f))
            val ago = relativeTimeShort(lastRefreshUnix)
            if (ago != null) {
                Text(
                    text = ago,
                    style = ChakaType.Caption.copy(fontFeatureSettings = "tnum"),
                )
                Spacer(Modifier.width(4.dp))
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isBusy,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = l10n.text(L10nKey.RefreshUsage),
                    tint = ChakaTheme.Muted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (!isUnlimited) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ChakaTheme.BarEmpty),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(tint),
                )
            }
        }

        DailyActivityStrip(
            l10n = l10n,
            points = points,
            expiry = expiry,
            tint = tint,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TailnetStrip(
    l10n: L10n,
    tailnets: List<TailnetProfile>,
    activeTailnetId: String?,
    isBusy: Boolean,
    onSwitch: (String?) -> Unit,
    onRequestRemove: (TailnetProfile) -> Unit,
    onCopyIp: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = l10n.text(L10nKey.Tailnet),
                style = ChakaType.Label.copy(color = ChakaTheme.Muted, fontWeight = FontWeight.SemiBold),
            )
            if (tailnets.isEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = l10n.text(L10nKey.TailnetNoneConnected),
                    style = ChakaType.Caption,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tailnets.forEach { profile ->
                val isActive = profile.id == activeTailnetId && profile.active
                val isPending = profile.status == "starting" || profile.status == "needs_auth"
                val hasError = !profile.error.isNullOrBlank()
                var menuOpen by remember { mutableStateOf(false) }

                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
                            .background(if (isActive) ChakaTheme.GlacierSoft else ChakaTheme.Surface)
                            .border(
                                1.dp,
                                when {
                                    isActive -> ChakaTheme.Glacier.copy(alpha = 0.55f)
                                    hasError -> ChakaTheme.Danger.copy(alpha = 0.45f)
                                    isPending -> ChakaTheme.Warning.copy(alpha = 0.45f)
                                    else -> ChakaTheme.Hairline
                                },
                                RoundedCornerShape(ChakaTheme.RadiusInner),
                            )
                            .combinedClickable(
                                enabled = !isBusy,
                                onClick = { onSwitch(if (isActive) null else profile.id) },
                                onLongClick = { menuOpen = true },
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isActive -> ChakaTheme.Glacier
                                        hasError -> ChakaTheme.Danger
                                        isPending -> ChakaTheme.Warning
                                        else -> ChakaTheme.Faint
                                    },
                                ),
                        )
                        Text(
                            text = profile.name,
                            color = if (isActive) ChakaTheme.Porcelain else ChakaTheme.Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }

                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = ChakaTheme.SurfaceHover,
                    ) {
                        profile.ips?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { ip ->
                            DropdownMenuItem(
                                text = { Text(l10n.format(L10nKey.CopyIPFormat, ip), color = ChakaTheme.Porcelain) },
                                onClick = {
                                    menuOpen = false
                                    onCopyIp(ip)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(l10n.text(L10nKey.RemoveEllipsis), color = ChakaTheme.Danger) },
                            onClick = {
                                menuOpen = false
                                onRequestRemove(profile)
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
                    .background(ChakaTheme.Surface)
                    .border(1.dp, ChakaTheme.HairlineStrong, RoundedCornerShape(ChakaTheme.RadiusInner))
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = l10n.text(L10nKey.AddTailnetTitle),
                    tint = ChakaTheme.CobaltBright,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = l10n.text(L10nKey.Add),
                    color = ChakaTheme.Porcelain,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun NodeGroupCard(
    l10n: L10n,
    group: NodeGroup,
    selectedNode: String,
    delays: Map<String, Int>,
    onSelect: (String) -> Unit,
    onCopyName: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
            .background(ChakaTheme.Surface)
            .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusCard)),
    ) {
        Text(
            text = l10n.groupLabel(group.id, group.label),
            style = ChakaType.CaptionStrong.copy(color = ChakaTheme.Faint),
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
        )
        group.nodes.forEachIndexed { idx, node ->
            if (idx > 0) {
                HorizontalDivider(
                    color = ChakaTheme.Hairline,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            NodeRow(
                l10n = l10n,
                node = node,
                isSelected = node.name == selectedNode,
                delayMs = delays[node.name] ?: node.delayMs,
                onSelect = { onSelect(node.name) },
                onCopyName = { onCopyName(node.name) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NodeRow(
    l10n: L10n,
    node: NodeItem,
    isSelected: Boolean,
    delayMs: Int?,
    onSelect: () -> Unit,
    onCopyName: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val tag = l10n.compactTag(node.compactTag)

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isSelected) ChakaTheme.CobaltSoft else Color.Transparent)
                .combinedClickable(
                    onClick = onSelect,
                    onLongClick = { menuOpen = true },
                )
                .padding(end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                    .background(if (isSelected) ChakaTheme.CobaltBright else Color.Transparent),
            )
            Spacer(Modifier.width(10.dp))
            node.flagEmoji?.let { flag ->
                Text(text = flag, fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = node.displayTitle,
                        style = ChakaType.BodyStrong.copy(
                            color = if (isSelected) ChakaTheme.Porcelain else ChakaTheme.Porcelain.copy(alpha = 0.9f),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (node.isEncrypted) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = l10n.text(L10nKey.EnhancedEncryption),
                            tint = ChakaTheme.CobaltBright,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    if (!tag.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(ChakaTheme.SurfaceHover)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = tag,
                                style = ChakaType.Caption.copy(fontSize = 10.sp, color = ChakaTheme.Muted),
                            )
                        }
                    }
                }
                val sub = node.subtitle?.takeIf { it.isNotBlank() }
                if (sub != null) {
                    Text(
                        text = sub,
                        style = ChakaType.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (delayMs != null && delayMs != 0) {
                Text(
                    text = if (delayMs < 0) l10n.text(L10nKey.Timeout) else "${delayMs}ms",
                    style = ChakaType.CaptionStrong.copy(
                        color = ChakaTheme.latencyColor(delayMs),
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
            if (isSelected) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = ChakaTheme.CobaltBright,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = ChakaTheme.SurfaceHover,
        ) {
            DropdownMenuItem(
                text = { Text(l10n.text(L10nKey.CopyLineName), color = ChakaTheme.Porcelain) },
                onClick = {
                    menuOpen = false
                    onCopyName()
                },
            )
        }
    }
}

@Composable
private fun ModeSegmentedControl(
    l10n: L10n,
    currentMode: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
            .background(ChakaTheme.Surface)
            .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusInner))
            .padding(2.dp),
    ) {
        ModeSegment(
            label = l10n.text(L10nKey.Smart),
            selected = currentMode == ProtocolV1.MODE_RULE,
            enabled = enabled,
            onClick = { onSelect(ProtocolV1.MODE_RULE) },
        )
        ModeSegment(
            label = l10n.text(L10nKey.Global),
            selected = currentMode == ProtocolV1.MODE_GLOBAL,
            enabled = enabled,
            onClick = { onSelect(ProtocolV1.MODE_GLOBAL) },
        )
    }
}

@Composable
private fun ModeSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (selected) ChakaTheme.SurfaceHover else Color.Transparent)
            .clickable(enabled = enabled && !selected, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) ChakaTheme.Porcelain else ChakaTheme.Faint,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

private fun relativeTimeShort(unixSecs: Long?): String? {
    if (unixSecs == null || unixSecs <= 0L) return null
    val delta = Duration.between(Instant.ofEpochSecond(unixSecs), Instant.now()).seconds.coerceAtLeast(0L)
    return when {
        delta < 60L -> "${delta}s"
        delta < 3600L -> "${delta / 60L}m"
        delta < 86400L -> "${delta / 3600L}h"
        else -> String.format(Locale.US, "%dd", delta / 86400L)
    }
}
