package xyz.asumi.chaka.vpn

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor

/**
 * Android VpnService skeleton hosting `ChakaCore.aar` (embedded mihomo + tsnet).
 *
 * M2 wiring:
 *   mobile.Mobile.init(filesDir.absolutePath, 0)
 *   val fd = builder.establish()
 *   mobile.Mobile.start(fd.detachFd().toLong())
 */
class ChakaVpnService : VpnService() {
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Build TUN interface and hand off detached FD to ChakaCore.aar in M2.
        return START_STICKY
    }

    override fun onDestroy() {
        tunInterface?.close()
        tunInterface = null
        super.onDestroy()
    }
}
