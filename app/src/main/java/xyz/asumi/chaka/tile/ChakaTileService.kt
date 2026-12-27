package xyz.asumi.chaka.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings Tile skeleton for single-tap Chaka toggle from notification shade.
 */
class ChakaTileService : TileService() {
    override fun onStartListening() {
        qsTile?.apply {
            label = "Chaka"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        // Toggle ChakaVpnService and update tile state from StateSnapshot in M2.
    }
}
