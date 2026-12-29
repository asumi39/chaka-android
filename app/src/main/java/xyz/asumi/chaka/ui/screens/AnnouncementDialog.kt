package xyz.asumi.chaka.ui.screens

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.core.ResolvedLocale
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.AnnouncementInfo
import xyz.asumi.chaka.ui.theme.ChakaTheme
import xyz.asumi.chaka.ui.theme.ChakaType
import java.net.URI

private const val OBSIDIAN_ARGB = 0xFF0E1320.toInt()

/**
 * Obsidian Indigo WebView modal host for optional backend-pushed H5 announcements.
 * Injects `--chaka-*` CSS tokens, `color-scheme: dark`, and `window.chaka` bridge.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AnnouncementDialog(
    announcement: AnnouncementInfo,
    appVersion: String,
    locale: ResolvedLocale,
    l10n: L10n,
    onDeepLink: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val initialUrl = announcement.validUrl ?: return
    val initialHost = remember(initialUrl) {
        runCatching { URI(initialUrl).host?.lowercase() }.getOrNull()
    }
    var pageTitle by remember(announcement.id) {
        mutableStateOf(announcement.title?.takeIf { it.isNotBlank() } ?: l10n.text(L10nKey.AnnouncementDefaultTitle))
    }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = { if (announcement.dismissible) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = announcement.dismissible,
            dismissOnClickOutside = announcement.dismissible,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(ChakaTheme.RadiusCard))
                .background(ChakaTheme.Canvas)
                .border(1.dp, ChakaTheme.HairlineStrong, RoundedCornerShape(ChakaTheme.RadiusCard)),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ChakaTheme.Surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pageTitle,
                    style = ChakaType.Headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { AndroidPlatform.openCustomTab(context, initialUrl) },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInBrowser,
                        contentDescription = l10n.text(L10nKey.OpenInBrowser),
                        tint = ChakaTheme.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = {
                        loadError = null
                        reloadNonce++
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = l10n.text(L10nKey.ReloadPage),
                        tint = ChakaTheme.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (announcement.dismissible) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = l10n.text(L10nKey.GotIt),
                            tint = ChakaTheme.Muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (progress in 1..99 && loadError == null) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = ChakaTheme.CobaltBright,
                    trackColor = ChakaTheme.Surface,
                )
            } else {
                HorizontalDivider(color = ChakaTheme.Hairline)
            }

            // WebView container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(ChakaTheme.Canvas),
            ) {
                val bridgeScript = remember(appVersion, locale.localeTag) {
                    buildBridgeScript(appVersion, locale.localeTag)
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(OBSIDIAN_ARGB)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.setSupportMultipleWindows(true)
                            settings.userAgentString = "${settings.userAgentString} Chaka/$appVersion"

                            addJavascriptInterface(
                                ChakaJsBridge(
                                    onClose = { if (announcement.dismissible) onDismiss() },
                                    onOpenExternal = { url -> AndroidPlatform.openCustomTab(ctx, url) },
                                ),
                                "chakaNative",
                            )

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    val cleaned = title?.trim().orEmpty()
                                    if (cleaned.isNotEmpty() && announcement.title.isNullOrBlank()) {
                                        pageTitle = cleaned
                                    }
                                }

                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message?,
                                ): Boolean {
                                    val url = view?.hitTestResult?.extra
                                    if (AndroidPlatform.isSafeHttpsUrl(url)) {
                                        AndroidPlatform.openCustomTab(ctx, url)
                                    }
                                    return false
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                    view?.evaluateJavascript(bridgeScript, null)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript(bridgeScript, null)
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val target = request?.url ?: return true
                                    val scheme = target.scheme?.lowercase().orEmpty()
                                    if (scheme == "chaka" || scheme == "asumi") {
                                        onDeepLink(target.toString())
                                        return true
                                    }
                                    if (scheme == "about") return false
                                    if (scheme != "https") return true
                                    val targetHost = target.host?.lowercase()
                                    if (targetHost != null && targetHost != initialHost) {
                                        AndroidPlatform.openCustomTab(ctx, target.toString())
                                        return true
                                    }
                                    return false
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        loadError = error?.description?.toString() ?: l10n.text(L10nKey.FailedToLoadPage)
                                    }
                                }
                            }

                            loadUrl(
                                initialUrl,
                                mapOf("Accept-Language" to locale.localeTag),
                            )
                        }
                    },
                    update = { webView ->
                        if ((webView.tag as? Int) != reloadNonce) {
                            webView.tag = reloadNonce
                            if (reloadNonce > 0) {
                                webView.loadUrl(initialUrl, mapOf("Accept-Language" to locale.localeTag))
                            }
                        }
                    },
                    onRelease = { webView ->
                        webView.stopLoading()
                        webView.removeJavascriptInterface("chakaNative")
                        webView.destroy()
                    },
                )

                if (loadError != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ChakaTheme.Canvas)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(l10n.text(L10nKey.FailedToLoadPage), style = ChakaType.Headline)
                        Spacer(Modifier.height(6.dp))
                        Text(loadError!!, style = ChakaType.Caption)
                        Spacer(Modifier.height(14.dp))
                        TextButton(
                            onClick = {
                                loadError = null
                                reloadNonce++
                            },
                        ) {
                            Text(l10n.text(L10nKey.Retry), color = ChakaTheme.CobaltBright)
                        }
                    }
                }
            }

            // Footer
            if (announcement.dismissible) {
                HorizontalDivider(color = ChakaTheme.Hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ChakaTheme.Surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChakaTheme.Cobalt,
                            contentColor = ChakaTheme.Porcelain,
                        ),
                        shape = RoundedCornerShape(ChakaTheme.RadiusInner),
                    ) {
                        Text(l10n.text(L10nKey.GotIt), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private class ChakaJsBridge(
    private val onClose: () -> Unit,
    private val onOpenExternal: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun close() {
        mainHandler.post(onClose)
    }

    @JavascriptInterface
    fun openExternal(url: String?) {
        val safe = url?.trim().orEmpty()
        if (!AndroidPlatform.isSafeHttpsUrl(safe)) return
        mainHandler.post { onOpenExternal(safe) }
    }
}

private fun buildBridgeScript(version: String, localeTag: String): String {
    val verEsc = version.replace("\\", "\\\\").replace("\"", "\\\"")
    val locEsc = localeTag.replace("\\", "\\\\").replace("\"", "\\\"")
    return """
        (function() {
          try {
            if (!document.querySelector('meta[name="color-scheme"]')) {
              var meta = document.createElement('meta');
              meta.name = 'color-scheme';
              meta.content = 'dark';
              (document.head || document.documentElement).appendChild(meta);
            }
            var root = document.documentElement.style;
            root.setProperty('--chaka-canvas', '#0E1320');
            root.setProperty('--chaka-surface', '#161D2E');
            root.setProperty('--chaka-text', '#F4F7FC');
            root.setProperty('--chaka-muted', '#ABB7CD');
            root.setProperty('--chaka-accent', '#4E77CE');
            window.chaka = Object.freeze({
              version: "$verEsc",
              locale: "$locEsc",
              close: function() {
                if (window.chakaNative) window.chakaNative.close();
              },
              openExternal: function(url) {
                if (window.chakaNative) window.chakaNative.openExternal(String(url || ''));
              }
            });
          } catch (e) {}
        })();
    """.trimIndent()
}
