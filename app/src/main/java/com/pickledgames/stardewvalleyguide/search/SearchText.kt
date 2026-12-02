package com.pickledgames.stardewvalleyguide.search

import java.text.Normalizer
import java.util.Locale

/**
 * The one spelling everything is compared in: lower-case, diacritics folded, apostrophes
 * dropped so `farmers` meets `Farmer's`, and any other punctuation a word break.
 *
 * Port of iOS `SearchText` (`Packages/SearchFeature/Sources/SearchFeature/SearchText.swift`
 * at `034ccf35`), which folds with Foundation's `folding(options: [.diacriticInsensitive,
 * .caseInsensitive, .widthInsensitive], locale: en_US_POSIX).lowercased()`. Foundation has
 * no JVM counterpart, so the fold is rebuilt from its observed behaviour (see [fold]).
 */
object SearchText {

    private val apostrophes = setOf(0x27, 0x2019, 0x2018, 0x02BC, 0x60)

    /**
     * The words of [text], each as UTF-8 bytes. Edit distance counts bytes; every name in
     * the corpus is ASCII once folded.
     */
    fun tokens(text: String): List<ByteArray> {
        val folded = fold(text)
        val words = mutableListOf<ByteArray>()
        val word = StringBuilder()
        var index = 0
        while (index < folded.length) {
            val scalar = folded.codePointAt(index)
            index += Character.charCount(scalar)
            if (scalar in apostrophes) continue
            if (isWordScalar(scalar)) {
                word.appendCodePoint(scalar)
            } else if (word.isNotEmpty()) {
                words += word.toString().toByteArray(Charsets.UTF_8)
                word.setLength(0)
            }
        }
        if (word.isNotEmpty()) words += word.toString().toByteArray(Charsets.UTF_8)
        return words
    }

    /** Swift's `isAlphabetic || numericType != nil`. */
    private fun isWordScalar(scalar: Int): Boolean {
        if (Character.isAlphabetic(scalar)) return true
        // getNumericValue is -1 only when the scalar has no numeric value (-2 for fractions).
        if (Character.getNumericValue(scalar) != -1) return true
        return when (Character.getType(scalar).toByte()) {
            Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
            else -> false
        }
    }

    /**
     * Width, case and diacritic folding, then lower-casing, as Foundation does it:
     * - width: full-width ASCII (`U+FF01`–`U+FF5E`) becomes ASCII, and the other half-width
     *   forms take their compatibility mapping;
     * - case: full case folding (`ß` → `ss`, `ﬁ` → `fi`), with no final-sigma rule;
     * - diacritics: after canonical decomposition, combining marks `U+0300`–`U+036F` go after
     *   any base, and every other non-spacing or enclosing mark goes after a Latin, Greek or
     *   Cyrillic base (below `U+0500`); marks of other scripts (Japanese dakuten, Devanagari
     *   virama, Arabic vowels) stay, and the text is recomposed so Hangul stays syllables.
     *
     * Edge cases where upper-then-lower casing differs from Foundation, each pinned in
     * `SearchTextTest` against output measured from Swift on macOS:
     * - `ẞ` (capital sharp s, `U+1E9E`) folds to `ss`, as `ß` does (casing alone gives `ß`);
     * - `ı` (dotless i, `U+0131`) stays `ı` (casing alone gives `i`), so `ı` and `i` are
     *   different letters, while `I` still folds to `i`;
     * - the iota subscript (`U+0345`, and the Greek letters that carry it, `ᾳ ῃ ῳ ᾀ ᾼ …`) is a
     *   diacritic and drops after a base (`ᾳ` → `α`; casing alone gives `αι`); a lone `U+0345`
     *   with nothing before it becomes `ι`.
     */
    internal fun fold(text: String): String {
        val caseFolded = StringBuilder(text.length)
        var hasBase = false
        var index = 0
        while (index < text.length) {
            val scalar = text.codePointAt(index)
            index += Character.charCount(scalar)
            val wide = foldWidth(scalar)
            caseFolded.append(foldCase(dropIotaSubscript(scalar, wide, hasBase)))
            val type = Character.getType(scalar).toByte()
            if (type != Character.NON_SPACING_MARK && type != Character.ENCLOSING_MARK) hasBase = true
        }
        val decomposed = Normalizer.normalize(caseFolded, Normalizer.Form.NFD)
        val stripped = StringBuilder(decomposed.length)
        var base = -1
        index = 0
        while (index < decomposed.length) {
            val scalar = decomposed.codePointAt(index)
            index += Character.charCount(scalar)
            val type = Character.getType(scalar).toByte()
            val isMark = type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK
            if (isMark && base >= 0) {
                if (scalar in 0x0300..0x036F || base < 0x0500) continue
            } else if (!isMark && type != Character.COMBINING_SPACING_MARK) {
                base = scalar
            }
            stripped.appendCodePoint(scalar)
        }
        return Normalizer.normalize(stripped, Normalizer.Form.NFC)
    }

    private fun foldWidth(scalar: Int): String = when (scalar) {
        in 0xFF01..0xFF5E -> String(Character.toChars(scalar - 0xFF01 + 0x21))
        // Half-width katakana and punctuation, and the full-width signs; the half-width
        // sound marks (U+FF9E, U+FF9F) and half-width Hangul are left as they are.
        in 0xFF61..0xFF9D, in 0xFFE0..0xFFEE ->
            Normalizer.normalize(String(Character.toChars(scalar)), Normalizer.Form.NFKC)
        else -> String(Character.toChars(scalar))
    }

    /**
     * Casing lowers the iota subscript to a spacing `ι` before the diacritic pass could drop
     * it, so it goes first: a lone `U+0345` after a base, and the `U+0345` in the canonical
     * decomposition of the precomposed Greek letters (all in `U+1F80`–`U+1FFC`).
     */
    private fun dropIotaSubscript(scalar: Int, text: String, hasBase: Boolean): String = when {
        scalar == IOTA_SUBSCRIPT -> if (hasBase) "" else text
        scalar in 0x1F80..0x1FFC -> {
            val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
            if (decomposed.indexOf(IOTA_SUBSCRIPT.toChar()) > 0) {
                Normalizer.normalize(decomposed.replace(IOTA_SUBSCRIPT.toChar().toString(), ""), Normalizer.Form.NFC)
            } else {
                text
            }
        }
        else -> text
    }

    private const val IOTA_SUBSCRIPT = 0x0345

    /**
     * One scalar at a time, so no context rule (final sigma) applies. `ẞ` and `ı` take
     * Foundation's folding, which casing alone does not give (see [fold]).
     */
    private fun foldCase(text: String): String = when (text) {
        "\u1E9E" -> "ss"
        "\u0131" -> text
        else -> text.uppercase(Locale.ROOT).lowercase(Locale.ROOT).let { lower ->
            // Per-scalar lowering keeps Σ as σ wherever it stands, as case folding does.
            if (lower.indexOf('ς') >= 0) lower.replace('ς', 'σ') else lower
        }
    }
}

/** Which edits a query term of a given length may contain, from SVG-125's Scope. */
object FuzzyRule {
    fun allowedEdits(forTermOfLength: Int): Int = when {
        forTermOfLength < 4 -> 0
        forTermOfLength <= 7 -> 1
        else -> 2
    }
}

/**
 * One search term, ready to compare with many words: plain Levenshtein distance by Myers'
 * bit-vector method, so a comparison is one machine word of work per byte of the word, with
 * nothing allocated. A term has at most 64 bytes in a comparison; [of] answers `null` past
 * that, and no indexed word is near that long.
 */
class FuzzyTerm private constructor(
    /** For each byte value, the term's positions holding that byte, as a bit set. */
    private val positions: LongArray,
    private val length: Int,
    /** The bit that says what happened at the term's last position. */
    private val last: Long,
) {

    fun distance(word: ByteArray): Int = distance(word, 0, word.size)

    /**
     * The distance to the [length] bytes of [words] from [offset], so the engine can score a
     * slice of a packed word list without copying it (iOS passes an `UnsafeBufferPointer`
     * slice, `SearchEngine.swift:221-224`). The one edit-distance loop: [distance] on a whole
     * array calls it with the array's full range.
     */
    fun distance(words: ByteArray, offset: Int, length: Int): Int {
        var distance = this.length
        var plus = -1L
        var minus = 0L
        for (position in offset until offset + length) {
            val equal = positions[words[position].toInt() and 0xFF]
            val vertical = equal or minus
            val horizontal = (((equal and plus) + plus) xor plus) or equal
            var up = minus or (horizontal or plus).inv()
            var down = plus and horizontal
            if (up and last != 0L) distance += 1 else if (down and last != 0L) distance -= 1
            up = (up shl 1) or 1L
            down = down shl 1
            plus = down or (vertical or up).inv()
            minus = up and vertical
        }
        return distance
    }

    companion object {
        fun of(term: ByteArray): FuzzyTerm? {
            if (term.size !in 1..64) return null
            val positions = LongArray(256)
            term.forEachIndexed { index, byte ->
                val slot = byte.toInt() and 0xFF
                positions[slot] = positions[slot] or (1L shl index)
            }
            return FuzzyTerm(positions, term.size, 1L shl (term.size - 1))
        }
    }
}
