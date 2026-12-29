package xyz.asumi.chaka.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.asumi.chaka.core.LatencyGrade
import xyz.asumi.chaka.core.LatencyTier
import xyz.asumi.chaka.protocol.ProtocolV1

/**
 * Chaka V2-2d Obsidian Indigo design tokens matching chaka-macos ChakaTheme.swift
 * and chaka-windows ObsidianIndigo.xaml.
 */
object ChakaTheme {
    // 3-tier dark surfaces (Level 0 canvas -> Level 1 surface -> Level 2 surfaceHover)
    val Canvas = Color(0xFF0E1320)
    val Surface = Color(0xFF161D2E)
    val SurfaceHover = Color(0xFF1E273C)
    val SurfacePressed = Color(0xFF232E47)

    // 3-tier WCAG AA ink ladder
    val Porcelain = Color(0xFFF4F7FC)
    val Muted = Color(0xFFABB7CD)
    val Faint = Color(0xFF808CA6)

    // Borders & dividers
    val Hairline = Porcelain.copy(alpha = 0.08f)
    val HairlineStrong = Porcelain.copy(alpha = 0.16f)
    val BarEmpty = Porcelain.copy(alpha = 0.09f)
    val BarEmptyActive = Porcelain.copy(alpha = 0.24f)

    // Brand accents
    val Cobalt = Color(0xFF4E77CE)
    val CobaltFillHover = Color(0xFF5E86DA)
    val CobaltBright = Color(0xFF6E96E8)
    val CobaltSoft = Color(0xFF4E77CE).copy(alpha = 0.14f)
    val Glacier = Color(0xFF41D1E0)
    val GlacierSoft = Color(0xFF41D1E0).copy(alpha = 0.14f)

    // Semantic status hues
    val Positive = Color(0xFF3ECF8E)
    val Warning = Color(0xFFF0B429)
    val Slow = Color(0xFFF0883E)
    val Danger = Color(0xFFEF7A82)
    val DangerSoft = Color(0xFFEF7A82).copy(alpha = 0.14f)
    val WarningSoft = Color(0xFFF0B429).copy(alpha = 0.14f)
    val PositiveSoft = Color(0xFF3ECF8E).copy(alpha = 0.14f)

    // Standardized spacing & geometry (4dp/8dp grid)
    val RadiusCard = 12.dp
    val RadiusControl = 10.dp
    val RadiusInner = 7.dp
    val PageMargin = 16.dp
    val SectionGap = 12.dp

    fun stateColor(trayState: String): Color = when (trayState) {
        ProtocolV1.TRAY_PROXY -> CobaltBright
        ProtocolV1.TRAY_PROXY_TAILNET -> Glacier
        else -> Faint
    }

    fun latencyColor(ms: Int): Color = when (LatencyTier.grade(ms)) {
        LatencyGrade.Positive -> Positive
        LatencyGrade.Warning -> Warning
        LatencyGrade.Slow -> Slow
        LatencyGrade.Danger -> Danger
    }
}

object ChakaType {
    val Title = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 24.sp,
        color = ChakaTheme.Porcelain,
    )
    val Headline = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 20.sp,
        color = ChakaTheme.Porcelain,
    )
    val Body = TextStyle(
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp,
        color = ChakaTheme.Porcelain,
    )
    val BodyStrong = TextStyle(
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 19.sp,
        color = ChakaTheme.Porcelain,
    )
    val Label = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp,
        color = ChakaTheme.Muted,
    )
    val Caption = TextStyle(
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 15.sp,
        color = ChakaTheme.Faint,
    )
    val CaptionStrong = TextStyle(
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 15.sp,
        color = ChakaTheme.Porcelain,
    )
    val TabularMetric = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 24.sp,
        color = ChakaTheme.Porcelain,
        fontFeatureSettings = "tnum",
    )
    val TabularSmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp,
        color = ChakaTheme.Muted,
        fontFeatureSettings = "tnum",
    )
    val Mono = TextStyle(
        fontSize = 12.sp,
        fontFamily = FontFamily.Monospace,
        color = ChakaTheme.Muted,
    )
}

private val ChakaColorScheme = darkColorScheme(
    primary = ChakaTheme.Cobalt,
    onPrimary = ChakaTheme.Porcelain,
    primaryContainer = ChakaTheme.CobaltSoft,
    onPrimaryContainer = ChakaTheme.CobaltBright,
    secondary = ChakaTheme.Glacier,
    onSecondary = ChakaTheme.Canvas,
    secondaryContainer = ChakaTheme.GlacierSoft,
    onSecondaryContainer = ChakaTheme.Glacier,
    background = ChakaTheme.Canvas,
    onBackground = ChakaTheme.Porcelain,
    surface = ChakaTheme.Surface,
    onSurface = ChakaTheme.Porcelain,
    surfaceVariant = ChakaTheme.SurfaceHover,
    onSurfaceVariant = ChakaTheme.Muted,
    outline = ChakaTheme.HairlineStrong,
    outlineVariant = ChakaTheme.Hairline,
    error = ChakaTheme.Danger,
    onError = ChakaTheme.Canvas,
    errorContainer = ChakaTheme.DangerSoft,
    onErrorContainer = ChakaTheme.Danger,
)

private val ChakaMaterialTypography = Typography(
    titleMedium = ChakaType.Title,
    titleSmall = ChakaType.Headline,
    bodyMedium = ChakaType.Body,
    bodySmall = ChakaType.Caption,
    labelMedium = ChakaType.Label,
    labelSmall = ChakaType.CaptionStrong,
)

@Composable
fun ChakaObsidianTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChakaColorScheme,
        typography = ChakaMaterialTypography,
        content = content,
    )
}
