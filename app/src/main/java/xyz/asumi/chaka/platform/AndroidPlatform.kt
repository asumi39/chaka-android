package xyz.asumi.chaka.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.Settings
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import java.net.URI

object AndroidPlatform {
    private const val OBSIDIAN_CANVAS_ARGB = 0xFF0E1320.toInt()

    fun isSafeHttpsUrl(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return false
        return runCatching {
            val uri = URI(s)
            uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun openCustomTab(context: Context, rawUrl: String?) {
        val url = rawUrl?.trim().orEmpty()
        if (!isSafeHttpsUrl(url)) return
        val parsed = Uri.parse(url)
        val launched = runCatching {
            val schemeParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(OBSIDIAN_CANVAS_ARGB)
                .setNavigationBarColor(OBSIDIAN_CANVAS_ARGB)
                .build()
            val intent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(schemeParams)
                .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setShowTitle(true)
                .build()
            if (context !is android.app.Activity) {
                intent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            intent.launchUrl(context, parsed)
        }.isSuccess
        if (!launched) {
            runCatching {
                val viewIntent = Intent(Intent.ACTION_VIEW, parsed).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(viewIntent)
            }
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val mgr = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        mgr.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(context: Context): String? {
        val mgr = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = mgr.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun openSystemVpnSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_VPN_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
