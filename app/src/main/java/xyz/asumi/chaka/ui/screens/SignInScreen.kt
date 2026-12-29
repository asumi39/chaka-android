package xyz.asumi.chaka.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.state.AppUiState
import xyz.asumi.chaka.ui.components.ChakanaEmblem
import xyz.asumi.chaka.ui.components.PriorityBanner
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType

@Composable
fun SignInScreen(
    uiState: AppUiState,
    onBind: (String) -> Unit,
    onDismissError: () -> Unit,
    onRetryError: () -> Unit,
    canRetryError: Boolean,
    onOpenSettings: () -> Unit,
    onInstallOrOpenUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
) {
    val context = LocalContext.current
    val l10n: L10n = uiState.l10n
    var linkInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChakaTheme.Canvas)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = ChakaTheme.PageMargin),
    ) {
        // Minimal top chrome with Settings trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = l10n.text(L10nKey.Settings),
                    tint = ChakaTheme.Muted,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ChakanaEmblem(trayState = ProtocolV1.TRAY_OFF, size = 56.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Chaka",
                style = ChakaType.Title.copy(fontSize = 24.sp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = l10n.text(L10nKey.SignInSubtitle),
                style = ChakaType.Body.copy(color = ChakaTheme.Muted),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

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
                modifier = Modifier.padding(bottom = if (uiState.visibleError != null || uiState.visibleUpdateBanner != null) 12.dp else 0.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
                    .background(ChakaTheme.Surface)
                    .border(1.dp, ChakaTheme.Hairline, RoundedCornerShape(ChakaTheme.RadiusCard))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = l10n.text(L10nKey.SignInFieldLabel),
                        style = ChakaType.Label.copy(color = ChakaTheme.Porcelain),
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            AndroidPlatform.readClipboardText(context)?.let { linkInput = it }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            tint = ChakaTheme.CobaltBright,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = l10n.text(L10nKey.Paste),
                            color = ChakaTheme.CobaltBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                OutlinedTextField(
                    value = linkInput,
                    onValueChange = { linkInput = it },
                    placeholder = {
                        Text(
                            text = l10n.text(L10nKey.SignInPlaceholder),
                            color = ChakaTheme.Faint,
                            fontSize = 13.sp,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(ChakaTheme.RadiusControl),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (linkInput.isNotBlank() && !uiState.isBusy) {
                                onBind(linkInput.trim())
                            }
                        },
                    ),
                    trailingIcon = {
                        if (linkInput.isNotEmpty()) {
                            IconButton(onClick = { linkInput = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = l10n.text(L10nKey.ClearInput),
                                    tint = ChakaTheme.Faint,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ChakaTheme.Canvas,
                        unfocusedContainerColor = ChakaTheme.Canvas,
                        focusedBorderColor = ChakaTheme.CobaltBright,
                        unfocusedBorderColor = ChakaTheme.HairlineStrong,
                        focusedTextColor = ChakaTheme.Porcelain,
                        unfocusedTextColor = ChakaTheme.Porcelain,
                        cursorColor = ChakaTheme.CobaltBright,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = { onBind(linkInput.trim()) },
                    enabled = linkInput.isNotBlank() && !uiState.isBusy,
                    shape = RoundedCornerShape(ChakaTheme.RadiusControl),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChakaTheme.Cobalt,
                        contentColor = ChakaTheme.Porcelain,
                        disabledContainerColor = ChakaTheme.Cobalt.copy(alpha = 0.35f),
                        disabledContentColor = ChakaTheme.Porcelain.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                ) {
                    if (uiState.isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = ChakaTheme.Porcelain,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = l10n.text(L10nKey.ContinueAction),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = l10n.text(L10nKey.SignInInviteHint),
                style = ChakaType.Caption,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
