package com.osratube.core.util

/**
 * Pure Kotlin text normalization for Arabic and Latin text.
 * Used for building search tokens and normalizing queries across Android, TV, Desktop, and iOS.
 *
 * Normalization rules:
 * 1. Arabic diacritics (tashkeel/harakat, shadda, sukun, tanween, dagger alef) are removed.
 * 2. Arabic tatweel (kashida U+0640) is removed.
 * 3. Alef variants (أ, إ, آ, ٱ) are unified to bare alef (ا).
 * 4. Taa Marbuta (ة) is unified to Haa (ه).
 * 5. Alef Maqsura (ى) and Farsi Yeh (ی) are unified to Yaa (ي).
 * 6. Latin letters are converted to lowercase with common diacritics/accents stripped.
 * 7. Punctuation, symbols, and whitespace are collapsed into single space separators.
 *
 * Note: Strings in Kotlin are immutable; normalizing never alters the original text.
 */
object TextNormalizer {

    const val CURRENT_VERSION: Int = 1

    fun normalize(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val sb = StringBuilder(input.length)

        for (c in input) {
            when {
                // 1. Skip Arabic diacritics and tatweel
                isIgnoredArabicChar(c) -> continue

                // 2. Latin ligature / digraph expansions
                c == 'ß' -> sb.append("ss")
                c == 'æ' || c == 'Æ' -> sb.append("ae")
                c == 'œ' || c == 'Œ' -> sb.append("oe")

                // 3. Alef variants -> bare alef (ا)
                c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ' -> sb.append('ا')

                // 4. Taa Marbuta (ة) -> Haa (ه)
                c == 'ة' -> sb.append('ه')

                // 5. Alef Maqsura (ى) / Farsi Yeh (ی) -> Yaa (ي)
                c == 'ى' || c == '\u06CC' -> sb.append('ي')

                // 6. Farsi Keheh -> Arabic Kaaf
                c == '\u06A9' -> sb.append('ك')

                // 7. General letter or digit
                c.isLetterOrDigit() -> {
                    val lower = c.lowercaseChar()
                    sb.append(stripLatinAccents(lower))
                }

                // 8. Punctuation, symbols, brackets, emoji, whitespace -> single space separator
                else -> {
                    if (sb.isNotEmpty() && sb.last() != ' ') {
                        sb.append(' ')
                    }
                }
            }
        }

        return sb.toString().trim()
    }

    private fun isIgnoredArabicChar(c: Char): Boolean {
        return when (c) {
            '\u0640' -> true // Tatweel / Kashida
            in '\u064B'..'\u065F' -> true // Tashkeel (harakat, shadda, sukun, tanween, subscript alef)
            '\u0670' -> true // Dagger Alef / Superscript Alef
            in '\u06D6'..'\u06DC' -> true // Quranic annotation signs
            in '\u06DF'..'\u06E8' -> true // More Quranic marks
            in '\u06EA'..'\u06ED' -> true // Quranic stop marks
            else -> false
        }
    }

    private fun stripLatinAccents(c: Char): Char = when (c) {
        'à', 'á', 'â', 'ã', 'ä', 'å', 'ā', 'ă', 'ą' -> 'a'
        'ç', 'ć', 'č', 'ĉ', 'ċ' -> 'c'
        'è', 'é', 'ê', 'ë', 'ē', 'ĕ', 'ė', 'ę', 'ě' -> 'e'
        'ì', 'í', 'î', 'ï', 'ī', 'ĭ', 'į', 'ı' -> 'i'
        'ñ', 'ń', 'ň', 'ņ' -> 'n'
        'ò', 'ó', 'ô', 'õ', 'ö', 'ø', 'ō', 'ŏ', 'ő' -> 'o'
        'ù', 'ú', 'û', 'ü', 'ũ', 'ū', 'ŭ', 'ů', 'ű', 'ų' -> 'u'
        'ý', 'ÿ', 'ŷ' -> 'y'
        'ž', 'ź', 'ż' -> 'z'
        'š', 'ś', 'ş', 'ŝ' -> 's'
        'ř', 'ŕ' -> 'r'
        'ł', 'ĺ', 'ľ' -> 'l'
        'đ', 'ď' -> 'd'
        'ť', 'ţ' -> 't'
        else -> c
    }
}
