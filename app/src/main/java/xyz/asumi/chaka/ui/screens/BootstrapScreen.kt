package xyz.asumi.chaka.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.ui.components.ChakanaEmblem
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType

@Composable
fun BootstrapScreen(
    l10n: L10n,
    isFailed: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChakaTheme.Canvas)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ChakanaEmblem(
                trayState = if (isFailed) ProtocolV1.TRAY_OFF else ProtocolV1.TRAY_PROXY,
                size = 56.dp,
            )

            Text(
                text = if (isFailed) l10n.text(L10nKey.CouldNotReachService) else l10n.text(L10nKey.StartingChaka),
                style = ChakaType.Title,
                textAlign = TextAlign.Center,
            )

            if (isFailed) {
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = ChakaType.Caption.copy(color = ChakaTheme.Danger),
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(ChakaTheme.RadiusControl),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChakaTheme.Cobalt,
                        contentColor = ChakaTheme.Porcelain,
                    ),
                ) {
                    Text(l10n.text(L10nKey.Retry))
                }
            } else {
                Spacer(Modifier.height(2.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = ChakaTheme.CobaltBright,
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}
