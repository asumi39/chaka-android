package xyz.asumi.chaka.core

import android.content.Context
import android.content.SharedPreferences

interface PreferencesStorage {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
    fun getBooleanOrNull(key: String): Boolean?
    fun putBoolean(key: String, value: Boolean)
    fun getStringSet(key: String): Set<String>
    fun putStringSet(key: String, value: Set<String>)
}

class SharedPrefsStorage(private val prefs: SharedPreferences) : PreferencesStorage {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }

    override fun getBooleanOrNull(key: String): Boolean? =
        if (prefs.contains(key)) prefs.getBoolean(key, false) else null

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun getStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()

    override fun putStringSet(key: String, value: Set<String>) {
        prefs.edit().putStringSet(key, value).apply()
    }

    companion object {
        fun fromContext(context: Context): SharedPrefsStorage =
            SharedPrefsStorage(context.getSharedPreferences("chaka_prefs", Context.MODE_PRIVATE))
    }
}

/**
 * Persists client preferences using tri-state startup semantics matching macOS/Windows:
 * auto-connect on boot stays off before sign-in, auto-enables once after a successful
 * sign-in when unset, and always honors explicit user toggles.
 */
class AppPreferences(private val storage: PreferencesStorage) {
    var language: AppLanguage
        get() = AppLanguage.fromWire(storage.getString(KEY_LANGUAGE))
        set(value) = storage.putString(KEY_LANGUAGE, value.wireValue)

    val hasExplicitAutoConnectOnBoot: Boolean
        get() = storage.getBooleanOrNull(KEY_AUTO_CONNECT_BOOT) != null

    var autoConnectOnBoot: Boolean?
        get() = storage.getBooleanOrNull(KEY_AUTO_CONNECT_BOOT)
        set(value) {
            if (value == null) storage.putString(KEY_AUTO_CONNECT_BOOT, null)
            else storage.putBoolean(KEY_AUTO_CONNECT_BOOT, value)
        }

    fun isAutoConnectOnBootEnabled(hasBoundAccount: Boolean): Boolean {
        storage.getBooleanOrNull(KEY_AUTO_CONNECT_BOOT)?.let { return it }
        return false
    }

    fun enablePostSignInDefaultsIfUnset() {
        if (storage.getBooleanOrNull(KEY_AUTO_CONNECT_BOOT) == null) {
            storage.putBoolean(KEY_AUTO_CONNECT_BOOT, true)
        }
    }

    var autoInstallUpdates: Boolean
        get() = storage.getBooleanOrNull(KEY_AUTO_INSTALL_UPDATES) ?: true
        set(value) = storage.putBoolean(KEY_AUTO_INSTALL_UPDATES, value)

    var dismissedUpdateVersion: String?
        get() = storage.getString(KEY_DISMISSED_UPDATE)
        set(value) = storage.putString(KEY_DISMISSED_UPDATE, value)

    var dismissedAnnouncements: Set<String>
        get() = storage.getStringSet(KEY_DISMISSED_ANNOUNCEMENTS)
        set(value) = storage.putStringSet(KEY_DISMISSED_ANNOUNCEMENTS, value)

    fun markAnnouncementDismissed(id: String) {
        if (id.isBlank()) return
        dismissedAnnouncements = dismissedAnnouncements + id
    }

    companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_AUTO_CONNECT_BOOT = "auto_connect_on_boot"
        const val KEY_AUTO_INSTALL_UPDATES = "auto_install_updates"
        const val KEY_DISMISSED_UPDATE = "dismissed_update_version"
        const val KEY_DISMISSED_ANNOUNCEMENTS = "dismissed_announcements"
    }
}
