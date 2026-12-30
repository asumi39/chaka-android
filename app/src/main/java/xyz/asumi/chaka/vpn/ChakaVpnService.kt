package xyz.asumi.chaka.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import xyz.asumi.chaka.BuildConfig
import xyz.asumi.chaka.ChakaApplication
import xyz.asumi.chaka.MainActivity
import xyz.asumi.chaka.R
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.tile.ChakaTileService
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Android VpnService hosting `ChakaCore.aar` (embedded mihomo + single-active tsnet).
 */
class ChakaVpnService : VpnService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isActive = AtomicBoolean(false)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var tunDescriptor: ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                serviceScope.launch { disconnectInternal() }
                return START_NOT_STICKY
            }
            ACTION_TOGGLE -> {
                if (isActive.get()) {
                    serviceScope.launch { disconnectInternal() }
                    return START_NOT_STICKY
                }
                promoteToForeground(buildNotification(connected = false))
                serviceScope.launch { connectInternal() }
                return START_STICKY
            }
            ACTION_CONNECT, null -> {
                promoteToForeground(buildNotification(connected = false))
                serviceScope.launch { connectInternal() }
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    override fun onRevoke() {
        serviceScope.launch { disconnectInternal() }
        super.onRevoke()
    }

    override fun onDestroy() {
        unregisterNetworkObserver()
        val app = ChakaApplication.instance
        app.coreBridge.setSocketProtector(null)
        if (isActive.compareAndSet(true, false)) {
            app.coreBridge.stop()
        }
        runCatching { tunDescriptor?.close() }
        tunDescriptor = null
        ChakaTileService.requestListening(this)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun connectInternal() {
        val app = ChakaApplication.instance
        val store = app.store
        if (isActive.get()) {
            updateNotification(connected = true)
            ChakaTileService.requestListening(this)
            return
        }

        try {
            app.coreBridge.init(filesDir.absolutePath, CORE_MEMORY_LIMIT_MB)
            app.coreBridge.setSocketProtector { fd -> protect(fd) }
            pushUnderlyingDns()

            val builder = Builder()
                .setSession("Chaka")
                .setMtu(TUN_MTU)
                .addAddress("172.19.0.1", 30)
                .addAddress("fdfe:dcba:9876::1", 126)
                .addRoute("0.0.0.0", 0)
                .addRoute("::", 0)
                .addDnsServer("172.19.0.2")
                .addDisallowedApplication(packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }

            val pfd = builder.establish()
                ?: throw IllegalStateException("Android refused to create the VPN interface.")
            tunDescriptor = pfd
            val detachedFd = pfd.detachFd()
            tunDescriptor = null

            app.coreBridge.start(detachedFd.toLong())
            isActive.set(true)
            registerNetworkObserver()
            updateNotification(connected = true)
            store.refreshStateFromCore()
            ChakaTileService.requestListening(this)
        } catch (err: Exception) {
            isActive.set(false)
            app.coreBridge.setSocketProtector(null)
            runCatching { tunDescriptor?.close() }
            tunDescriptor = null
            store.reportVpnError(err.message ?: "Failed to start VPN.")
            stopForegroundCompat()
            ChakaTileService.requestListening(this)
            stopSelf()
        }
    }

    private fun disconnectInternal() {
        val app = ChakaApplication.instance
        unregisterNetworkObserver()
        app.coreBridge.setSocketProtector(null)
        app.coreBridge.stop()
        isActive.set(false)
        runCatching { tunDescriptor?.close() }
        tunDescriptor = null
        app.store.refreshStateFromCore()
        stopForegroundCompat()
        ChakaTileService.requestListening(this)
        stopSelf()
    }

    private fun registerNetworkObserver() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        unregisterNetworkObserver()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!isActive.get()) return
                pushUnderlyingDns(cm, network)
                ChakaApplication.instance.coreBridge.reconcileNetwork()
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                if (!isActive.get()) return
                val caps = cm.getNetworkCapabilities(network) ?: return
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return
                val csv = extractDnsCsv(linkProperties)
                if (csv.isNotEmpty()) {
                    ChakaApplication.instance.coreBridge.updateSystemDns(csv)
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(cb)
            networkCallback = cb
        }
    }

    private fun unregisterNetworkObserver() {
        val cb = networkCallback ?: return
        networkCallback = null
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
    }

    private fun pushUnderlyingDns(
        cm: ConnectivityManager? = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager,
        preferredNetwork: Network? = null,
    ) {
        if (cm == null) return
        val servers = linkedSetOf<String>()
        if (preferredNetwork != null) {
            val caps = cm.getNetworkCapabilities(preferredNetwork)
            if (caps != null && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                cm.getLinkProperties(preferredNetwork)?.dnsServers?.forEach { addr ->
                    addr.hostAddress?.takeIf { it.isNotBlank() }?.let(servers::add)
                }
            }
        }
        if (servers.isEmpty()) {
            @Suppress("DEPRECATION")
            cm.allNetworks.forEach { net ->
                val caps = cm.getNetworkCapabilities(net) ?: return@forEach
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@forEach
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return@forEach
                cm.getLinkProperties(net)?.dnsServers?.forEach { addr ->
                    addr.hostAddress?.takeIf { it.isNotBlank() }?.let(servers::add)
                }
            }
        }
        ChakaApplication.instance.coreBridge.updateSystemDns(servers.joinToString(","))
    }

    private fun extractDnsCsv(lp: LinkProperties): String =
        lp.dnsServers.mapNotNull { it.hostAddress?.takeIf { a -> a.isNotBlank() } }.joinToString(",")

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun updateNotification(connected: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIF_ID, buildNotification(connected))
    }

    private fun buildNotification(connected: Boolean): Notification {
        val app = ChakaApplication.instance
        val ui = app.store.uiState.value
        val l10n = ui.l10n
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val disconnectIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ChakaVpnService::class.java).apply { action = ACTION_DISCONNECT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = if (connected) l10n.text(L10nKey.Connected) else l10n.text(L10nKey.Connecting)
        val line = ui.state?.selectedNodeItem?.displayTitle ?: l10n.text(L10nKey.Protected)
        val tailnet = ui.state?.activeTailnet?.name?.takeIf { it.isNotBlank() }
        val text = if (connected && tailnet != null) "$line · $tailnet" else line

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_chaka)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(0xFF4E77CE.toInt())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, l10n.text(L10nKey.Disconnect), disconnectIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.vpn_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.vpn_channel_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_CONNECT = "${BuildConfig.APPLICATION_ID}.vpn.CONNECT"
        const val ACTION_DISCONNECT = "${BuildConfig.APPLICATION_ID}.vpn.DISCONNECT"
        const val ACTION_TOGGLE = "${BuildConfig.APPLICATION_ID}.vpn.TOGGLE"
        private const val CHANNEL_ID = "chaka_vpn_status"
        private const val NOTIF_ID = 1001
        private const val TUN_MTU = 9000
        private const val CORE_MEMORY_LIMIT_MB = 128L

        fun startConnect(context: Context) {
            val intent = Intent(context, ChakaVpnService::class.java).apply { action = ACTION_CONNECT }
            context.startForegroundService(intent)
        }

        fun startDisconnect(context: Context) {
            val intent = Intent(context, ChakaVpnService::class.java).apply { action = ACTION_DISCONNECT }
            context.startService(intent)
        }

        fun startToggle(context: Context) {
            val intent = Intent(context, ChakaVpnService::class.java).apply { action = ACTION_TOGGLE }
            context.startForegroundService(intent)
        }
    }
}
