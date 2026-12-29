package xyz.asumi.chaka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.asumi.chaka.core.AppLanguage
import xyz.asumi.chaka.core.L10n
import xyz.asumi.chaka.core.L10nKey
import xyz.asumi.chaka.core.ResolvedLocale

class LocalizationTests {
    @Test
    fun allLocalesHaveCompleteKeySetParity() {
        val expectedKeys = L10nKey.entries.toSet()
        for (locale in ResolvedLocale.entries) {
            val table = L10n.tableFor(locale)
            assertEquals("Key mismatch for ${locale.localeTag}", expectedKeys, table.keys)
            for ((key, value) in table) {
                assertFalse("Empty string for ${locale.localeTag}/$key", value.isBlank())
            }
        }
    }

    @Test
    fun systemLocaleResolutionMatchesSpec() {
        assertEquals(ResolvedLocale.ZhHant, AppLanguage.resolveSystem("zh-TW"))
        assertEquals(ResolvedLocale.ZhHant, AppLanguage.resolveSystem("zh-Hant-HK"))
        assertEquals(ResolvedLocale.ZhHant, AppLanguage.resolveSystem("zh_MO"))
        assertEquals(ResolvedLocale.ZhHans, AppLanguage.resolveSystem("zh-CN"))
        assertEquals(ResolvedLocale.ZhHans, AppLanguage.resolveSystem("zh-Hans-SG"))
        assertEquals(ResolvedLocale.ZhHans, AppLanguage.resolveSystem("zh"))
        assertEquals(ResolvedLocale.En, AppLanguage.resolveSystem("en-US"))
        assertEquals(ResolvedLocale.En, AppLanguage.resolveSystem("ja-JP"))
    }

    @Test
    fun wireRoundTripAndFormatting() {
        for (lang in AppLanguage.entries) {
            assertEquals(lang, AppLanguage.fromWire(lang.wireValue))
        }
        val en = L10n.forLocale(ResolvedLocale.En)
        assertEquals("Expires 2026-12-31", en.format(L10nKey.ExpiresPrefix, "2026-12-31"))
        assertEquals("Japan Residential", en.groupLabel("jp_residential", "fallback"))
        assertEquals("Relay", en.compactTag("relay"))
        assertTrue(en.text(L10nKey.SignInPlaceholder).contains("https://"))
    }
}
