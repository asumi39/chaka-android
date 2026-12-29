package xyz.asumi.chaka.core

import java.util.Locale

/**
 * Extracts uppercase ISO 3166-1 alpha-2 country codes from Regional Indicator
 * flag emojis, structured region IDs, or node names, and converts ISO codes to flag emojis.
 */
object FlagCode {
    private const val REGIONAL_INDICATOR_START = 0x1F1E6
    private const val REGIONAL_INDICATOR_END = 0x1F1FF

    private val nonCountryPrefixes = setOf(
        "cf", "cdn", "other", "all", "auto", "direct", "global", "relay",
    )

    fun extractIsoCode(regionFlag: String?, region: String? = null, nodeName: String? = null): String? {
        extractFromRegionalIndicators(regionFlag)?.let { return it }
        extractFromRegionId(region)?.let { return it }
        return extractFromRegionalIndicators(nodeName)
    }

    fun isoToFlagEmoji(isoCode: String): String? {
        val code = isoCode.trim().uppercase(Locale.ROOT)
        if (code.length != 2 || !code[0].isAsciiLetter() || !code[1].isAsciiLetter()) return null
        val first = REGIONAL_INDICATOR_START + (code[0] - 'A')
        val second = REGIONAL_INDICATOR_START + (code[1] - 'A')
        return buildString {
            append(Character.toChars(first))
            append(Character.toChars(second))
        }
    }

    private fun extractFromRegionalIndicators(raw: String?): String? {
        if (raw.isNullOrEmpty()) return null
        var prev = -1
        var i = 0
        while (i < raw.length) {
            val cp = raw.codePointAt(i)
            i += Character.charCount(cp)
            if (cp in REGIONAL_INDICATOR_START..REGIONAL_INDICATOR_END) {
                if (prev >= 0) {
                    val c1 = ('A' + (prev - REGIONAL_INDICATOR_START))
                    val c2 = ('A' + (cp - REGIONAL_INDICATOR_START))
                    return "$c1$c2"
                }
                prev = cp
            } else {
                prev = -1
            }
        }
        return null
    }

    private fun extractFromRegionId(region: String?): String? {
        val s = region?.trim().orEmpty()
        if (s.isEmpty()) return null
        val candidate = s.split('_', '-', ' ', limit = 2).first()
        if (candidate.length != 2 || !candidate[0].isAsciiLetter() || !candidate[1].isAsciiLetter()) {
            return null
        }
        if (candidate.lowercase(Locale.ROOT) in nonCountryPrefixes) return null
        return candidate.uppercase(Locale.ROOT)
    }

    private fun Char.isAsciiLetter(): Boolean = this in 'A'..'Z' || this in 'a'..'z'
}
