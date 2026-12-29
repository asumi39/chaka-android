package xyz.asumi.chaka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import xyz.asumi.chaka.core.FlagCode

class FlagCodeTests {
    @Test
    fun extractsIsoCodesAndBuildsFlags() {
        assertEquals("US", FlagCode.extractIsoCode("🇺🇸", "us_direct", "node"))
        assertEquals("JP", FlagCode.extractIsoCode(null, "jp_direct", "node"))
        assertEquals("JP", FlagCode.extractIsoCode(null, "cf_relay", "🇯🇵RS-Hysteria2"))
        assertNull(FlagCode.extractIsoCode(null, "cf_relay", "plain-node"))
        assertEquals("🇯🇵", FlagCode.isoToFlagEmoji("jp"))
        assertEquals("🇺🇸", FlagCode.isoToFlagEmoji("US"))
        assertNull(FlagCode.isoToFlagEmoji("123"))
    }
}
