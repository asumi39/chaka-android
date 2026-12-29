package xyz.asumi.chaka.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowCircleUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.asumi.chaka.core.AppUpdatePhase
import xyz.asumi.chaka.core.AppUpdateStage
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.protocol.UpdateInfo
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType
import kotlin.math.roundToInt

/**
 * Single highest-priority inline banner matching macOS PriorityBannerView:
 * error > update_required > update_available.
 */
@Composable
fun PriorityBanner(
    l10n: L10n,
    errorMessage: String?,
    canRetryError: Boolean,
    onRetryError: () -> Unit,
    onDismissError: () -> Unit,
    visibleUpdate: UpdateInfo?,
    updatePhase: AppUpdatePhase,
    canSelfUpdate: Boolean,
    onInstallOrOpenUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        !errorMessage.isNullOrBlank() -> {
            BannerContainer(
                accent = ChakaTheme.Danger,
                background = ChakaTheme.DangerSoft,
                modifier = modifier,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ChakaTheme.Danger,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = errorMessage,
                        style = ChakaType.Caption.copy(color = ChakaTheme.Porcelain, fontSize = 12.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (canRetryError) {
                        Spacer(Modifier.width(8.dp))
                        BannerActionPill(
                            text = l10n.text(L10nKey.Retry),
                            accent = ChakaTheme.Danger,
                            onClick = onRetryError,
                        )
                    }
                    IconButton(
                        onClick = onDismissError,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = l10n.text(L10nKey.DismissError),
                            tint = ChakaTheme.Muted,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }

        visibleUpdate != null -> {
            val isRequired = visibleUpdate.status == ProtocolV1.UPDATE_REQUIRED
            val accent = if (isRequired) ChakaTheme.Warning else ChakaTheme.CobaltBright
            val bg = if (isRequired) ChakaTheme.WarningSoft else ChakaTheme.CobaltSoft
            val targetLabel = if (isRequired) {
                visibleUpdate.displayMinVersion.ifEmpty { visibleUpdate.displayLatestVersion }
            } else {
                visibleUpdate.displayLatestVersion
            }
            val title = if (isRequired) {
                l10n.format(L10nKey.UpdateRequiredTitle, targetLabel)
            } else {
                l10n.format(L10nKey.UpdateAvailableTitle, targetLabel)
            }

            val buttonLabel = when (updatePhase.stage) {
                AppUpdateStage.ReadyToInstall -> l10n.text(L10nKey.InstallUpdate)
                AppUpdateStage.Downloading -> l10n.format(
                    L10nKey.DownloadingUpdate,
                    "${(updatePhase.progress * 100.0).roundToInt().coerceIn(0, 100)}%",
                )
                AppUpdateStage.Verifying -> l10n.text(L10nKey.VerifyingUpdate)
                else -> if (canSelfUpdate) l10n.text(L10nKey.UpdateNow) else l10n.text(L10nKey.DownloadUpdate)
            }

            BannerContainer(accent = accent, background = bg, modifier = modifier) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isRequired) Icons.Rounded.WarningAmber else Icons.Rounded.ArrowCircleUp,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = ChakaType.CaptionStrong.copy(color = ChakaTheme.Porcelain, fontSize = 12.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (updatePhase.stage == AppUpdateStage.ReadyToInstall && !updatePhase.version.isNullOrBlank()) {
                                Text(
                                    text = l10n.format(L10nKey.UpdateReadyToInstall, updatePhase.version),
                                    style = ChakaType.Caption.copy(color = ChakaTheme.Muted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (isRequired) {
                                Text(
                                    text = l10n.text(L10nKey.UpdateRequiredBody),
                                    style = ChakaType.Caption.copy(color = ChakaTheme.Muted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        if (!updatePhase.isTransferring) {
                            BannerActionPill(
                                text = buttonLabel,
                                accent = accent,
                                onClick = onInstallOrOpenUpdate,
                            )
                        }
                        if (!isRequired && !updatePhase.isTransferring) {
                            IconButton(
                                onClick = onDismissUpdate,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = l10n.text(L10nKey.Dismiss),
                                    tint = ChakaTheme.Muted,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }

                    if (updatePhase.isTransferring) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            LinearProgressIndicator(
                                progress = {
                                    if (updatePhase.stage == AppUpdateStage.Verifying) 1f
                                    else updatePhase.progress.toFloat().coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape),
                                color = accent,
                                trackColor = ChakaTheme.HairlineStrong,
                            )
                            Text(
                                text = buttonLabel,
                                style = ChakaType.Caption.copy(color = ChakaTheme.Muted, fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerContainer(
    accent: Color,
    background: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ChakaTheme.RadiusControl))
            .background(background)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(ChakaTheme.RadiusControl))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        content()
    }
}

@Composable
private fun BannerActionPill(
    text: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(ChakaTheme.RadiusInner))
            .background(accent.copy(alpha = 0.2f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(ChakaTheme.RadiusInner))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = ChakaTheme.Porcelain,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
