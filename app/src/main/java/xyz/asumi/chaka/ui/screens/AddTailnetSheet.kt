package xyz.asumi.chaka.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.AddEmbeddedTailnetParams
import xyz.asumi.chaka.protocol.StartTailnetLoginParams
import xyz.asumi.chaka.protocol.TailnetProfile
import xyz.asumi.chaka.state.AppUiState
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTailnetSheet(
    uiState: AppUiState,
    onDismiss: () -> Unit,
    onStartOAuth: (StartTailnetLoginParams, (TailnetProfile?) -> Unit) -> Unit,
    onAddWithAuthKey: (AddEmbeddedTailnetParams, (Boolean) -> Unit) -> Unit,
    onCancelOAuth: (String) -> Unit,
) {
    val context = LocalContext.current
    val l10n = uiState.l10n
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf("") }
    var hostname by remember { mutableStateOf("") }
    var authKey by remember { mutableStateOf("") }
    var exitNode by remember { mutableStateOf("") }
    var acceptRoutes by remember { mutableStateOf(true) }
    var showAdvanced by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var pendingProfileId by remember { mutableStateOf<String?>(null) }

    val pendingProfile = pendingProfileId?.let { id ->
        uiState.state?.tailnets?.firstOrNull { it.id == id }
    }

    // Auto-close sheet once OAuth completes
    LaunchedEffect(pendingProfile?.status, pendingProfile?.active) {
        if (pendingProfile != null && (pendingProfile.status == "running" || pendingProfile.active)) {
            onDismiss()
        }
    }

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
                .padding(horizontal = ChakaTheme.PageMargin, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(l10n.text(L10nKey.AddTailnetTitle), style = ChakaType.Title)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = l10n.text(L10nKey.Cancel), tint = ChakaTheme.Muted)
                }
            }

            if (pendingProfileId != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
                        .background(ChakaTheme.Surface)
                        .border(1.dp, ChakaTheme.HairlineStrong, RoundedCornerShape(ChakaTheme.RadiusCard))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = ChakaTheme.Glacier,
                        strokeWidth = 2.5.dp,
                    )
                    Text(l10n.text(L10nKey.WaitingForTailscaleSignIn), style = ChakaType.Headline)
                    Text(l10n.text(L10nKey.WaitingForTailscaleSignInBody), style = ChakaType.Caption)
                    val authUrl = pendingProfile?.authUrl
                    if (!authUrl.isNullOrBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { AndroidPlatform.openCustomTab(context, authUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = ChakaTheme.Cobalt, contentColor = ChakaTheme.Porcelain),
                                shape = RoundedCornerShape(ChakaTheme.RadiusInner),
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(l10n.text(L10nKey.OpenBrowser), fontSize = 12.5.sp)
                            }
                            OutlinedButton(
                                onClick = { AndroidPlatform.copyToClipboard(context, "Tailscale Auth", authUrl) },
                                shape = RoundedCornerShape(ChakaTheme.RadiusInner),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = ChakaTheme.Porcelain, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(l10n.text(L10nKey.CopyLink), color = ChakaTheme.Porcelain, fontSize = 12.5.sp)
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            val id = pendingProfileId
                            pendingProfileId = null
                            if (id != null) onCancelOAuth(id)
                        },
                    ) {
                        Text(l10n.text(L10nKey.CancelSignIn), color = ChakaTheme.Danger)
                    }
                }
            } else {
                Text(l10n.text(L10nKey.TailnetOAuthSubtitle), style = ChakaType.Caption.copy(color = ChakaTheme.Muted))

                localError?.let { msg ->
                    Text(msg, style = ChakaType.Caption.copy(color = ChakaTheme.Danger))
                }

                TailnetTextField(
                    label = l10n.text(L10nKey.FieldName),
                    placeholder = l10n.text(L10nKey.FieldNameOptionalPlaceholder),
                    value = name,
                    onValueChange = {
                        name = it
                        localError = null
                    },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvanced = !showAdvanced }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(l10n.text(L10nKey.AdvancedOptions), style = ChakaType.Label.copy(color = ChakaTheme.CobaltBright))
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = ChakaTheme.CobaltBright,
                        modifier = Modifier.size(18.dp),
                    )
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TailnetTextField(
                            label = l10n.text(L10nKey.FieldHostname),
                            placeholder = l10n.text(L10nKey.FieldHostnamePlaceholder),
                            value = hostname,
                            onValueChange = { hostname = it },
                        )
                        TailnetTextField(
                            label = l10n.text(L10nKey.FieldAuthKey),
                            placeholder = l10n.text(L10nKey.FieldAuthKeyPlaceholder),
                            value = authKey,
                            onValueChange = { authKey = it },
                        )
                        TailnetTextField(
                            label = l10n.text(L10nKey.FieldExitNode),
                            placeholder = l10n.text(L10nKey.FieldExitNodePlaceholder),
                            value = exitNode,
                            onValueChange = { exitNode = it },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(l10n.text(L10nKey.AcceptSubnetRoutes), style = ChakaType.Body, modifier = Modifier.weight(1f))
                            Switch(
                                checked = acceptRoutes,
                                onCheckedChange = { acceptRoutes = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ChakaTheme.Porcelain,
                                    checkedTrackColor = ChakaTheme.Cobalt,
                                ),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                val usingKey = authKey.isNotBlank()
                Button(
                    enabled = !uiState.isBusy,
                    shape = RoundedCornerShape(ChakaTheme.RadiusControl),
                    colors = ButtonDefaults.buttonColors(containerColor = ChakaTheme.Cobalt, contentColor = ChakaTheme.Porcelain),
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    onClick = {
                        if (usingKey) {
                            if (name.isBlank()) {
                                localError = l10n.text(L10nKey.TailnetNameRequiredForKey)
                                return@Button
                            }
                            onAddWithAuthKey(
                                AddEmbeddedTailnetParams(
                                    name = name.trim(),
                                    hostname = hostname.trim().ifEmpty { null },
                                    authKey = authKey.trim(),
                                    acceptRoutes = acceptRoutes,
                                    exitNode = exitNode.trim().ifEmpty { null },
                                ),
                            ) { ok ->
                                if (ok) onDismiss()
                            }
                        } else {
                            onStartOAuth(
                                StartTailnetLoginParams(
                                    name = name.trim().ifEmpty { null },
                                    hostname = hostname.trim().ifEmpty { null },
                                    acceptRoutes = acceptRoutes,
                                    exitNode = exitNode.trim().ifEmpty { null },
                                ),
                            ) { prof ->
                                if (prof != null) {
                                    pendingProfileId = prof.id
                                }
                            }
                        }
                    },
                ) {
                    if (uiState.isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ChakaTheme.Porcelain, strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = if (usingKey) l10n.text(L10nKey.Add) else l10n.text(L10nKey.SignInWithTailscale),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TailnetTextField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = ChakaType.CaptionStrong.copy(color = ChakaTheme.Muted))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = ChakaTheme.Faint, fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(ChakaTheme.RadiusControl),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ChakaTheme.Surface,
                unfocusedContainerColor = ChakaTheme.Surface,
                focusedBorderColor = ChakaTheme.CobaltBright,
                unfocusedBorderColor = ChakaTheme.HairlineStrong,
                focusedTextColor = ChakaTheme.Porcelain,
                unfocusedTextColor = ChakaTheme.Porcelain,
                cursorColor = ChakaTheme.CobaltBright,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
