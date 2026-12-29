package xyz.asumi.chaka

import android.app.Application
import xyz.asumi.chaka.core.AppPreferences
import xyz.asumi.chaka.core.CoreClient
import xyz.asumi.chaka.core.MobileCoreBridge
import xyz.asumi.chaka.core.SharedPrefsStorage
import xyz.asumi.chaka.state.AppStore
import xyz.asumi.chaka.updater.AndroidAppUpdater

class ChakaApplication : Application() {
    lateinit var coreBridge: MobileCoreBridge
        private set
    lateinit var coreClient: CoreClient
        private set
    lateinit var preferences: AppPreferences
        private set
    lateinit var updater: AndroidAppUpdater
        private set
    lateinit var store: AppStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        coreBridge = MobileCoreBridge()
        coreClient = CoreClient(coreBridge)
        preferences = AppPreferences(SharedPrefsStorage.fromContext(this))
        updater = AndroidAppUpdater(this)
        store = AppStore(this, coreBridge, coreClient, preferences, updater)
    }

    companion object {
        lateinit var instance: ChakaApplication
            private set
    }
}
