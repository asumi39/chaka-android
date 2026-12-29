package xyz.asumi.chaka.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import xyz.asumi.chaka.core.AppPreferences
import xyz.asumi.chaka.core.SharedPrefsStorage
import java.io.File

/**
 * Restores VPN connection on boot only when auto-connect on boot is explicitly enabled
 * (auto-enabled after first successful sign-in), an account is persisted, and VPN consent exists.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val prefs = AppPreferences(SharedPrefsStorage.fromContext(context))
        val hasAccount = File(context.filesDir, "account.json").isFile
        if (!hasAccount) return
        if (!prefs.isAutoConnectOnBootEnabled(hasBoundAccount = true)) return
        if (VpnService.prepare(context) != null) return
        runCatching {
            ChakaVpnService.startConnect(context)
        }
    }
}
