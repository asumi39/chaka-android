package xyz.asumi.chaka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.asumi.chaka.core.AppLanguage
import xyz.asumi.chaka.core.AppPreferences
import xyz.asumi.chaka.core.PreferencesStorage

private class InMemoryStorage : PreferencesStorage {
    private val strings = mutableMapOf<String, String>()
    private val bools = mutableMapOf<String, Boolean>()
    private val sets = mutableMapOf<String, Set<String>>()

    override fun getString(key: String): String? = strings[key]
    override fun putString(key: String, value: String?) {
        if (value == null) strings.remove(key) else strings[key] = value
    }

    override fun getBooleanOrNull(key: String): Boolean? = bools[key]
    override fun putBoolean(key: String, value: Boolean) {
        bools[key] = value
    }

    override fun getStringSet(key: String): Set<String> = sets[key] ?: emptySet()
    override fun putStringSet(key: String, value: Set<String>) {
        sets[key] = value.toSet()
    }
}

class PreferencesTests {
    @Test
    fun startupDefaultsEnableOnlyAfterSignInWhenUnset() {
        val prefs = AppPreferences(InMemoryStorage())
        assertFalse(prefs.hasExplicitAutoConnectOnBoot)
        assertFalse(prefs.isAutoConnectOnBootEnabled(hasBoundAccount = false))
        assertFalse(prefs.isAutoConnectOnBootEnabled(hasBoundAccount = true))

        prefs.enablePostSignInDefaultsIfUnset()
        assertTrue(prefs.hasExplicitAutoConnectOnBoot)
        assertTrue(prefs.isAutoConnectOnBootEnabled(hasBoundAccount = true))

        // Explicit opt-out must survive subsequent sign-ins.
        prefs.autoConnectOnBoot = false
        prefs.enablePostSignInDefaultsIfUnset()
        assertFalse(prefs.isAutoConnectOnBootEnabled(hasBoundAccount = true))
    }

    @Test
    fun languageAndDismissedAnnouncementsPersist() {
        val prefs = AppPreferences(InMemoryStorage())
        prefs.language = AppLanguage.ZhHant
        assertEquals(AppLanguage.ZhHant, prefs.language)

        prefs.markAnnouncementDismissed("ann-1")
        assertTrue("ann-1" in prefs.dismissedAnnouncements)
    }
}
