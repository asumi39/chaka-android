package xyz.asumi.chaka.core

import mobile.Mobile
import mobile.SocketProtector
import mobile.StateCallback

/**
 * Abstraction over `ChakaCore.aar`'s `mobile.Mobile` FFI entrypoint.
 */
interface CoreBridge {
    fun init(dataDir: String, memoryLimitMB: Long)
    fun setCallback(listener: ((String) -> Unit)?)
    fun setSocketProtector(protector: ((Int) -> Boolean)?)
    fun updateSystemDns(csvServers: String)
    fun start(tunFd: Long)
    fun stop()
    fun reconcileNetwork()
    fun shutdown()
    fun call(requestJson: String): String
}

class MobileCoreBridge : CoreBridge {
    override fun init(dataDir: String, memoryLimitMB: Long) {
        Mobile.init(dataDir, memoryLimitMB)
    }

    override fun setCallback(listener: ((String) -> Unit)?) {
        if (listener == null) {
            Mobile.setCallback(null)
            return
        }
        Mobile.setCallback(object : StateCallback {
            override fun onState(snapshotJSON: String?) {
                if (!snapshotJSON.isNullOrEmpty()) {
                    listener(snapshotJSON)
                }
            }
        })
    }

    override fun setSocketProtector(protector: ((Int) -> Boolean)?) {
        if (protector == null) {
            Mobile.setSocketProtector(null)
            return
        }
        Mobile.setSocketProtector(object : SocketProtector {
            override fun protect(fd: Long): Boolean = protector(fd.toInt())
        })
    }

    override fun updateSystemDns(csvServers: String) {
        Mobile.updateSystemDNS(csvServers)
    }

    override fun start(tunFd: Long) {
        Mobile.start(tunFd)
    }

    override fun stop() {
        Mobile.stop()
    }

    override fun reconcileNetwork() {
        Mobile.reconcileNetwork()
    }

    override fun shutdown() {
        Mobile.shutdown()
    }

    override fun call(requestJson: String): String = Mobile.call(requestJson)
}
