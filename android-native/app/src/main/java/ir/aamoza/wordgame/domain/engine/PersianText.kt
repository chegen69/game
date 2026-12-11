package ir.aamoza.wordgame.domain.engine

object PersianText {

    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640\\u200C\\u200D\\s]")
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    /**
     * Normalizes Persian/Arabic letter variants into canonical Persian characters
     * for exact word & crossword matching.
     */
    fun normalizePersian(input: String): String {
        if (input.isEmpty()) return ""
        val cleaned = DIACRITICS_REGEX.replace(input, "")
        val sb = StringBuilder(cleaned.length)
        for (ch in cleaned) {
            sb.append(
                when (ch) {
                    '\u0643' -> '\u06A9' // ك -> ک
                    '\u064A', '\u0649', '\u0626', '\u06CC', '\u06D0' -> '\u06CC' // ي/ى/ئ -> ی
                    '\u0622', '\u0623', '\u0625', '\u0671' -> '\u0627' // آ/أ/إ/ٱ -> ا
                    '\u0624' -> '\u0648' // ؤ -> و
                    '\u0629', '\u06C0', '\u06BE' -> '\u0647' // ة/ۀ/ھ -> ه
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    /**
     * Normalizes variant glyphs while preserving Alef Madda (آ) for display tiles.
     */
    fun normalizePersianDisplay(input: String): String {
        if (input.isEmpty()) return ""
        val cleaned = DIACRITICS_REGEX.replace(input, "")
        val sb = StringBuilder(cleaned.length)
        for (ch in cleaned) {
            sb.append(
                when (ch) {
                    '\u0643' -> '\u06A9'
                    '\u064A', '\u0649', '\u06CC', '\u06D0' -> '\u06CC'
                    '\u0623', '\u0625', '\u0671' -> '\u0627'
                    '\u0629', '\u06C0', '\u06BE' -> '\u0647'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    fun splitPersianLetters(word: String): List<String> {
        val display = normalizePersianDisplay(word)
        return display.map { it.toString() }
    }

    fun toPersianDigits(value: Int): String = toPersianDigits(value.toString())

    fun toPersianDigits(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            if (ch in '0'..'9') {
                sb.append(PERSIAN_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Checks whether [word] can be constructed from the multiset of [availableLetters].
     */
    fun canFormWord(word: String, availableLetters: List<String>): Boolean {
        val normWord = normalizePersian(word)
        if (normWord.length < 2) return false

        val pool = HashMap<Char, Int>(availableLetters.size * 2)
        for (letter in availableLetters) {
            val normLetter = normalizePersian(letter)
            for (ch in normLetter) {
                pool[ch] = (pool[ch] ?: 0) + 1
            }
        }

        for (ch in normWord) {
            val count = pool[ch] ?: 0
            if (count <= 0) return false
            pool[ch] = count - 1
        }
        return true
    }
}
