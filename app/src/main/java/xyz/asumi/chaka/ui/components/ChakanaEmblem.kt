package xyz.asumi.chaka.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.ui.theme.ChakaTheme
import kotlin.math.hypot
import kotlin.math.min

/**
 * Exact D4-symmetric rounded 2-step Chakana brand emblem drawn natively in Compose Canvas,
 * matching chaka-macos ChakanaEmblem.swift.
 */
@Composable
fun ChakanaEmblem(
    trayState: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val isActive = trayState != ProtocolV1.TRAY_OFF
    val hasTailnet = trayState == ProtocolV1.TRAY_PROXY_TAILNET
    val activeAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "chakanaActiveAlpha",
    )
    val tailnetAlpha by animateFloatAsState(
        targetValue = if (hasTailnet) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "chakanaTailnetAlpha",
    )

    Canvas(modifier = modifier.size(size)) {
        val dim = min(this.size.width, this.size.height)
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val path = buildChakanaPath(cx, cy, dim)

        // Inactive outline layer
        if (activeAlpha < 0.999f) {
            val inactiveAlpha = 1f - activeAlpha
            val outerStroke = maxOf(1.4.dp.toPx(), dim * 0.085f)
            val innerStroke = maxOf(1.2.dp.toPx(), dim * 0.07f)
            drawPath(
                path = path,
                color = ChakaTheme.Muted.copy(alpha = 0.85f * inactiveAlpha),
                style = Stroke(width = outerStroke, join = StrokeJoin.Round),
            )
            val holeSize = dim * 0.25f
            val holeRadius = dim * 0.075f
            drawRoundRect(
                color = ChakaTheme.Muted.copy(alpha = 0.75f * inactiveAlpha),
                topLeft = Offset(cx - holeSize / 2f, cy - holeSize / 2f),
                size = Size(holeSize, holeSize),
                cornerRadius = CornerRadius(holeRadius, holeRadius),
                style = Stroke(width = innerStroke),
            )
        }

        // Active satin porcelain fill layer
        if (activeAlpha > 0.001f) {
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(
                        ChakaTheme.Porcelain,
                        Color(0xFFDCE2F1),
                    ),
                    start = Offset(cx - dim * 0.44f, cy - dim * 0.44f),
                    end = Offset(cx + dim * 0.44f, cy + dim * 0.44f),
                ),
                alpha = activeAlpha,
            )
            val holeSize = dim * 0.27f
            val holeRadius = dim * 0.068f
            drawRoundRect(
                color = ChakaTheme.Canvas,
                topLeft = Offset(cx - holeSize / 2f, cy - holeSize / 2f),
                size = Size(holeSize, holeSize),
                cornerRadius = CornerRadius(holeRadius, holeRadius),
                alpha = activeAlpha,
            )
            if (tailnetAlpha > 0.001f) {
                drawCircle(
                    color = ChakaTheme.Glacier,
                    radius = dim * 0.0725f,
                    center = Offset(cx, cy),
                    alpha = activeAlpha * tailnetAlpha,
                )
            }
        }
    }
}

private fun buildChakanaPath(cx: Float, cy: Float, size: Float): Path {
    val armRatio = 0.30f
    val cornerRatio = 0.11f
    val h = size * 0.44f
    val a = h * armRatio
    val step = (h - a) / 2f
    val m = a + step
    val pts = listOf(
        Offset(cx - a, cy - h), Offset(cx + a, cy - h),
        Offset(cx + a, cy - m), Offset(cx + m, cy - m),
        Offset(cx + m, cy - a), Offset(cx + h, cy - a),
        Offset(cx + h, cy + a), Offset(cx + m, cy + a),
        Offset(cx + m, cy + m), Offset(cx + a, cy + m),
        Offset(cx + a, cy + h), Offset(cx - a, cy + h),
        Offset(cx - a, cy + m), Offset(cx - m, cy + m),
        Offset(cx - m, cy + a), Offset(cx - h, cy + a),
        Offset(cx - h, cy - a), Offset(cx - m, cy - a),
        Offset(cx - m, cy - m), Offset(cx - a, cy - m),
    )
    val r = min(step * 0.45f, size * cornerRatio)
    val path = Path()
    for (i in pts.indices) {
        val prev = pts[(i - 1 + pts.size) % pts.size]
        val curr = pts[i]
        val next = pts[(i + 1) % pts.size]
        val d1 = hypot(prev.x - curr.x, prev.y - curr.y)
        val d2 = hypot(next.x - curr.x, next.y - curr.y)
        val p1 = Offset(curr.x + (prev.x - curr.x) / d1 * r, curr.y + (prev.y - curr.y) / d1 * r)
        val p2 = Offset(curr.x + (next.x - curr.x) / d2 * r, curr.y + (next.y - curr.y) / d2 * r)
        if (i == 0) {
            path.moveTo(p1.x, p1.y)
        } else {
            path.lineTo(p1.x, p1.y)
        }
        path.quadraticTo(curr.x, curr.y, p2.x, p2.y)
    }
    path.close()
    return path
}
