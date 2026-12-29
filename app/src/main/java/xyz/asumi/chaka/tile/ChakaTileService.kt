package xyz.asumi.chaka.tile

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import xyz.asumi.chaka.ChakaApplication
import xyz.asumi.chaka.MainActivity
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.vpn.ChakaVpnService

/**
 * Quick Settings Tile for single-tap Chaka VPN toggle from the notification shade.
 */
class ChakaTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        val app = ChakaApplication.instance
        val snap = app.store.uiState.value.state
        if (snap?.account?.bound == true && VpnService.prepare(this) == null) {
            if (snap.connected) {
                ChakaVpnService.startDisconnect(this)
            } else {
                ChakaVpnService.startConnect(this)
            }
            return
        }
        launchMainActivity()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val ui = ChakaApplication.instance.store.uiState.value
        val snap = ui.state
        val connected = snap?.connected == true
        tile.label = "Chaka"
        tile.state = if (connected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                connected -> snap?.selectedNodeItem?.displayTitle ?: ui.l10n.text(L10nKey.Connected)
                snap?.account?.bound == true -> ui.l10n.text(L10nKey.Disconnected)
                else -> ui.l10n.text(L10nKey.SignedOut)
            }
        }
        tile.updateTile()
    }

    private fun launchMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        fun requestListening(context: Context) {
            runCatching {
                requestListeningState(context, ComponentName(context, ChakaTileService::class.java))
            }
        }
    }
}
