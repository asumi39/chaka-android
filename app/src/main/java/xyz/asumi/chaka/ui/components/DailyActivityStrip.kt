package xyz.asumi.chaka.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.protocol.ByteFormat
import xyz.asumi.chaka.protocol.DailyTrafficPoint
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType

/**
 * 14-day daily usage bar chart matching macOS DailyActivityStrip.swift.
 * Tapping a bar reveals that day's date and byte total; tapping again clears selection.
 */
@Composable
fun DailyActivityStrip(
    l10n: L10n,
    points: List<DailyTrafficPoint>,
    expiry: String?,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    var selectedSlot by remember { mutableStateOf<Int?>(null) }
    val peak = remember(points) { points.maxOfOrNull { maxOf(0L, it.totalBytes) } ?: 0L }
    val slots = remember(points) { normalizeSlots(points) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ChakaTheme.Hairline),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                slots.forEachIndexed { idx, point ->
                    val bytes = maxOf(0L, point?.totalBytes ?: 0L)
                    val ratio = if (peak > 0L) (bytes.toFloat() / peak.toFloat()).coerceIn(0f, 1f) else 0f
                    val barHeight = if (bytes > 0L) maxOf(3.dp, 18.dp * ratio) else 2.dp
                    val isSelected = selectedSlot == idx
                    val barColor = when {
                        bytes > 0L && isSelected -> tint
                        bytes > 0L -> tint.copy(alpha = 0.72f)
                        isSelected -> ChakaTheme.BarEmptyActive
                        else -> ChakaTheme.BarEmpty
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                selectedSlot = if (selectedSlot == idx) null else idx
                            },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(barHeight)
                                .clip(
                                    if (bytes > 0L) RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
                                    else RoundedCornerShape(0.dp),
                                )
                                .background(barColor),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val picked = selectedSlot?.let { slots.getOrNull(it) }
            if (selectedSlot != null) {
                if (picked != null) {
                    Text(
                        text = shortDateLabel(picked.day),
                        style = ChakaType.Caption.copy(fontFeatureSettings = "tnum"),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = ByteFormat.human(picked.totalBytes),
                        style = ChakaType.CaptionStrong.copy(fontFeatureSettings = "tnum"),
                    )
                } else {
                    Text(
                        text = l10n.text(L10nKey.NoData),
                        style = ChakaType.Caption.copy(color = ChakaTheme.Muted),
                    )
                }
            } else {
                val leftLabel = expiry?.takeIf { it.isNotBlank() }?.let {
                    l10n.format(L10nKey.ExpiresPrefix, it)
                } ?: l10n.text(L10nKey.ThisMonth)
                Text(
                    text = leftLabel,
                    style = ChakaType.Caption.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = if (peak > 0L) l10n.format(L10nKey.PeakPrefix, ByteFormat.human(peak))
                else l10n.text(L10nKey.NoUsageYet),
                style = ChakaType.Caption.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun normalizeSlots(raw: List<DailyTrafficPoint>): List<DailyTrafficPoint?> {
    val count = 14
    return if (raw.size >= count) {
        raw.takeLast(count)
    } else {
        List<DailyTrafficPoint?>(count - raw.size) { null } + raw
    }
}

private fun shortDateLabel(raw: String): String {
    val parts = raw.split('-')
    return if (parts.size == 3) "${parts[1]}-${parts[2]}" else raw
}
