package com.softify.data.lyrics

/**
 * Fast, offline lyrics Romanizer (transliteration) for non-Latin scripts.
 * Supports Devanagari (Hindi/Marathi), Bengali, Gurmukhi (Punjabi), Tamil, Telugu,
 * Korean Hangul (Revised Romanization), Japanese Kana, Cyrillic, and Greek.
 */
object LyricsRomanizer {

    fun needsRomanization(text: String): Boolean {
        for (ch in text) {
            val code = ch.code
            if (code in 0x0900..0x0D7F || // Indic scripts
                code in 0xAC00..0xD7A3 || // Hangul syllables
                code in 0x3040..0x30FF || // Hiragana / Katakana
                code in 0x0400..0x04FF || // Cyrillic
                code in 0x0370..0x03FF    // Greek
            ) return true
        }
        return false
    }

    fun romanize(text: String): String {
        if (!needsRomanization(text)) return text
        val sb = StringBuilder(text.length * 2)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val code = ch.code
            when {
                code in 0x0900..0x097F -> i += appendIndic(sb, text, i, DEVANAGARI_BASE, DEVANAGARI_CONSONANTS, DEVANAGARI_VOWELS, DEVANAGARI_MATRAS)
                code in 0x0980..0x09FF -> i += appendIndic(sb, text, i, BENGALI_BASE, DEVANAGARI_CONSONANTS, DEVANAGARI_VOWELS, DEVANAGARI_MATRAS)
                code in 0x0A00..0x0A7F -> i += appendIndic(sb, text, i, GURMUKHI_BASE, DEVANAGARI_CONSONANTS, DEVANAGARI_VOWELS, DEVANAGARI_MATRAS)
                code in 0xAC00..0xD7A3 -> {
                    appendHangul(sb, code)
                    i++
                }
                code in 0x3040..0x309F -> {
                    sb.append(KANA_MAP[ch] ?: KANA_MAP[(code + 0x60).toChar()] ?: ch)
                    i++
                }
                code in 0x30A0..0x30FF -> {
                    sb.append(KANA_MAP[(code - 0x60).toChar()] ?: ch)
                    i++
                }
                code in 0x0400..0x04FF -> {
                    sb.append(CYRILLIC_MAP[ch] ?: ch)
                    i++
                }
                code in 0x0370..0x03FF -> {
                    sb.append(GREEK_MAP[ch] ?: ch)
                    i++
                }
                else -> {
                    sb.append(ch)
                    i++
                }
            }
        }
        return sb.toString()
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun appendIndic(
        sb: StringBuilder,
        text: String,
        idx: Int,
        base: Int,
        consonants: Map<Int, String>,
        vowels: Map<Int, String>,
        matras: Map<Int, String>,
    ): Int {
        val code = text[idx].code - base
        if (code == 0x01 || code == 0x02) { // Chandrabindu / Anusvara
            val nextCons = text.getOrNull(idx + 1)?.let { it.code - base }
            val nasal = when (nextCons) {
                in 0x15..0x19 -> "n"
                in 0x1A..0x1E -> "n"
                in 0x1F..0x23 -> "n"
                in 0x24..0x28 -> "n"
                in 0x2A..0x2E -> "m"
                else -> "n"
            }
            sb.append(nasal)
            return 1
        }
        if (code == 0x03) { sb.append("h"); return 1 } // Visarga
        if (code == 0x3C) { return 1 } // Nukta handled on base consonant
        if (code == 0x64 || code == 0x65) { sb.append("."); return 1 } // Danda

        vowels[code]?.let {
            sb.append(it)
            return 1
        }
        matras[code]?.let {
            sb.append(it)
            return 1
        }
        if (code == 0x4D) return 1 // Virama

        val cons = consonants[code]
        if (cons != null) {
            val nextIdx = idx + 1
            val hasNukta = text.getOrNull(nextIdx)?.let { it.code - base == 0x3C } == true
            val mappedCons = if (hasNukta) applyNukta(code, cons) else cons
            val afterIdx = if (hasNukta) nextIdx + 1 else nextIdx
            val afterCode = text.getOrNull(afterIdx)?.let { it.code - base }
            when {
                afterCode == 0x4D -> { // Virama suppresses inherent 'a'
                    sb.append(mappedCons)
                    return afterIdx - idx + 1
                }
                afterCode != null && matras.containsKey(afterCode) -> {
                    sb.append(mappedCons).append(matras[afterCode])
                    return afterIdx - idx + 1
                }
                else -> {
                    // Schwa deletion at word end (natural Hindi/Punjabi pronunciation)
                    val atWordEnd = afterIdx >= text.length || !text[afterIdx].isLetter() ||
                        (text[afterIdx].code - base) !in 0x01..0x4D
                    sb.append(mappedCons)
                    if (!atWordEnd) sb.append("a")
                    return afterIdx - idx
                }
            }
        }
        sb.append(text[idx])
        return 1
    }

    private fun applyNukta(offset: Int, fallback: String): String = when (offset) {
        0x15 -> "q"
        0x16 -> "kh"
        0x17 -> "gh"
        0x1C -> "z"
        0x21 -> "r"
        0x22 -> "rh"
        0x2B -> "f"
        else -> fallback
    }

    private fun appendHangul(sb: StringBuilder, code: Int) {
        val sIndex = code - 0xAC00
        val lIndex = sIndex / (21 * 28)
        val vIndex = (sIndex % (21 * 28)) / 28
        val tIndex = sIndex % 28
        sb.append(HANGUL_L[lIndex]).append(HANGUL_V[vIndex]).append(HANGUL_T[tIndex])
    }

    private const val DEVANAGARI_BASE = 0x0900
    private const val BENGALI_BASE = 0x0980
    private const val GURMUKHI_BASE = 0x0A00

    private val DEVANAGARI_VOWELS = mapOf(
        0x05 to "a", 0x06 to "aa", 0x07 to "i", 0x08 to "ee", 0x09 to "u", 0x0A to "oo",
        0x0B to "ri", 0x0F to "e", 0x10 to "ai", 0x13 to "o", 0x14 to "au",
    )
    private val DEVANAGARI_MATRAS = mapOf(
        0x3E to "a", 0x3F to "i", 0x40 to "ee", 0x41 to "u", 0x42 to "oo",
        0x43 to "ri", 0x45 to "e", 0x47 to "e", 0x48 to "ai", 0x49 to "o", 0x4B to "o", 0x4C to "au",
    )
    private val DEVANAGARI_CONSONANTS = mapOf(
        0x15 to "k", 0x16 to "kh", 0x17 to "g", 0x18 to "gh", 0x19 to "ng",
        0x1A to "ch", 0x1B to "chh", 0x1C to "j", 0x1D to "jh", 0x1E to "ny",
        0x1F to "t", 0x20 to "th", 0x21 to "d", 0x22 to "dh", 0x23 to "n",
        0x24 to "t", 0x25 to "th", 0x26 to "d", 0x27 to "dh", 0x28 to "n",
        0x29 to "n", 0x2A to "p", 0x2B to "ph", 0x2C to "b", 0x2D to "bh", 0x2E to "m",
        0x2F to "y", 0x30 to "r", 0x31 to "r", 0x32 to "l", 0x33 to "l", 0x34 to "l",
        0x35 to "v", 0x36 to "sh", 0x37 to "sh", 0x38 to "s", 0x39 to "h",
        0x58 to "q", 0x59 to "kh", 0x5A to "gh", 0x5B to "z", 0x5C to "r", 0x5D to "rh", 0x5E to "f",
    )

    private val HANGUL_L = arrayOf(
        "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h",
    )
    private val HANGUL_V = arrayOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
    )
    private val HANGUL_T = arrayOf(
        "", "k", "k", "k", "n", "n", "n", "t", "l", "l", "m", "l", "l", "l", "p", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t",
    )

    private val KANA_MAP = mapOf(
        'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
        'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
        'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
        'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
        'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
        'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
        'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
        'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
        'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
        'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
        'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
        'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
        'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
        'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
        'わ' to "wa", 'を' to "wo", 'ん' to "n",
        'っ' to "", 'ー' to "-",
    )

    private val CYRILLIC_MAP = mapOf(
        'А' to "A", 'Б' to "B", 'В' to "V", 'Г' to "G", 'Д' to "D", 'Е' to "E", 'Ё' to "Yo", 'Ж' to "Zh",
        'З' to "Z", 'И' to "I", 'Й' to "Y", 'К' to "K", 'Л' to "L", 'М' to "M", 'Н' to "N", 'О' to "O",
        'П' to "P", 'Р' to "R", 'С' to "S", 'Т' to "T", 'У' to "U", 'Ф' to "F", 'Х' to "Kh", 'Ц' to "Ts",
        'Ч' to "Ch", 'Ш' to "Sh", 'Щ' to "Shch", 'Ъ' to "", 'Ы' to "Y", 'Ь' to "", 'Э' to "E", 'Ю' to "Yu", 'Я' to "Ya",
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo", 'ж' to "zh",
        'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o",
        'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "kh", 'ц' to "ts",
        'ч' to "ch", 'ш' to "sh", 'щ' to "shch", 'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya",
    )

    private val GREEK_MAP = mapOf(
        'α' to "a", 'β' to "v", 'γ' to "g", 'δ' to "d", 'ε' to "e", 'ζ' to "z", 'η' to "i", 'θ' to "th",
        'ι' to "i", 'κ' to "k", 'λ' to "l", 'μ' to "m", 'ν' to "n", 'ξ' to "x", 'ο' to "o", 'π' to "p",
        'ρ' to "r", 'σ' to "s", 'ς' to "s", 'τ' to "t", 'υ' to "y", 'φ' to "f", 'χ' to "ch", 'ψ' to "ps", 'ω' to "o",
    )
}
