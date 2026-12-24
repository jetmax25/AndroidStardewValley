package com.pickledgames.stardewvalleyguide.assistant

import java.text.BreakIterator
import java.text.Normalizer
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * The keyword search over the knowledge chunks: a port of iOS `KnowledgeSearchService.swift` at `034ccf35`.
 * Same terms, same [Double] arithmetic, same order (score, then chunk id; equal ids keep the file's order).
 *
 * iOS adds a chunk's term scores in the order of a Swift `Set`, which differs on every run; here it is the order
 * the terms appear.
 */
class KnowledgeSearch(private val chunks: List<KnowledgeChunk>, entityRoutes: List<EntityRoute>) {
    private val routesBySlug = entityRoutes.associateBy { it.slug }

    /** Each chunk's title, headings, body and data type, lower-cased. */
    private val haystacks = chunks.map {
        SwiftText.lowercased((listOf(it.title) + it.headingPath + listOf(it.body, it.dataType)).joinToString(" "))
    }

    private val documentFrequency: Map<String, Int> = HashMap<String, Int>().also { counts ->
        for (haystack in haystacks) {
            for (term in tokenize(haystack).toSet()) counts.merge(term, 1, Int::plus)
        }
    }

    /** iOS's `n`: the largest document frequency, not the number of chunks. */
    private val chunkCount = max(documentFrequency.values.maxOrNull() ?: 1, 1)

    val chunkTotal: Int get() = chunks.size
    val routeTotal: Int get() = routesBySlug.size

    fun search(query: String, limit: Int = 8): List<KnowledgeSearchResult> {
        val lower = SwiftText.lowercased(query)
        val terms = expandedTerms(lower)
        if (terms.isEmpty()) return emptyList()

        val scored = ArrayList<KnowledgeSearchResult>()
        for (i in chunks.indices) {
            val score = score(terms, haystacks[i]) + intentBoost(lower, chunks[i], haystacks[i])
            if (score > 0) scored += KnowledgeSearchResult(chunks[i], score)
        }
        return scored
            .sortedWith { a, b ->
                if (a.score == b.score) a.chunk.id.compareTo(b.chunk.id) else b.score.compareTo(a.score)
            }
            .take(limit)
    }

    fun route(slug: String): EntityRoute? = routesBySlug[slug]

    fun routes(slugs: List<String>): List<EntityRoute> = slugs.mapNotNull { routesBySlug[it] }

    private fun expandedTerms(lower: String): List<String> {
        val terms = tokenize(lower).filterNot { it in STOP_WORDS }.toMutableList()

        if (SwiftText.contains(lower, "cave") || SwiftText.contains(lower, "level")) {
            terms += listOf("mines", "mine", "floor", "floors")
        }
        if (SwiftText.contains(lower, "mine")) terms += listOf("floor", "floors")
        if (mentionsMiningOreIntent(lower)) terms += listOf("gold", "ore", "gold ore")
        if (SwiftText.contains(lower, "legend") && !SwiftText.contains(lower, "legendary")) terms += "legendary"

        return terms.distinct()
    }

    /** The words of an already lower-cased text: runs of letters and numbers, two characters or more. */
    private fun tokenize(lower: String): List<String> {
        val words = ArrayList<String>()
        var start = -1
        var length = 0

        fun end(at: Int) {
            if (start >= 0 && length >= 2) words += lower.substring(start, at)
            start = -1
            length = 0
        }

        SwiftText.forEachCharacter(lower) { from, _ ->
            if (SwiftText.isLetterOrNumber(lower.codePointAt(from))) {
                if (start < 0) start = from
                length++
            } else {
                end(from)
            }
        }
        end(lower.length)
        return words
    }

    private fun mentionsMiningOreIntent(lower: String): Boolean =
        ORE_WORDS.any { SwiftText.contains(lower, it) } && MINE_WORDS.any { SwiftText.contains(lower, it) }

    private fun score(terms: List<String>, haystack: String): Double {
        var total = 0.0
        for (term in terms) {
            val occurrences = occurrences(term, haystack)
            if (occurrences <= 0) continue
            val df = (documentFrequency[term] ?: 1).toDouble()
            val idf = ln((chunkCount.toDouble() + 1.0) / (df + 1.0)) + 1.0
            val lengthBoost = 1.0 + min(SwiftText.length(term).toDouble() * 0.1, 1.0)
            total += occurrences.toDouble() * lengthBoost * idf
        }
        return total
    }

    /** Non-overlapping matches, capped at [MAX_OCCURRENCES]. The corpus has no combining marks (tested). */
    private fun occurrences(term: String, haystack: String): Int {
        var count = 0
        var at = haystack.indexOf(term)
        while (at >= 0 && count < MAX_OCCURRENCES) {
            count++
            at = haystack.indexOf(term, at + term.length)
        }
        return count
    }

    private fun intentBoost(lower: String, chunk: KnowledgeChunk, haystack: String): Double {
        var boost = 0.0

        if (mentionsMiningOreIntent(lower)) {
            val hasGoldOrePhrase = "gold ore" in haystack
            val hasFloorTable = "81-89" in haystack || "101-109" in haystack

            if (hasGoldOrePhrase) boost += 18
            if (hasFloorTable) boost += 16
            if ("gold ore in abundance" in haystack) boost += 10
            if (chunk.dataType == "walkthrough") boost += 4
            if ("mines" in SwiftText.lowercased(chunk.headingPath.joinToString(" "))) boost += 6

            if (SwiftText.contains(lower, "gold") && !hasGoldOrePhrase) boost -= 10
            if ("golden scroll" in haystack || "golden light" in haystack || "gold quality" in haystack ||
                "gold star" in haystack || ("losing" in haystack && "gold" in haystack)
            ) {
                boost -= 12
            }
        }

        if (SwiftText.contains(lower, "legend") || SwiftText.contains(lower, "legendary")) {
            if ("legendary fish" in haystack || "legendary" in haystack) boost += 6
        }

        if (GIFT_WORDS.any { SwiftText.contains(lower, it) }) {
            if (chunk.dataType == "villager" || "loved gift" in haystack) boost += 4
        }

        return boost
    }

    private companion object {
        const val MAX_OCCURRENCES = 4

        val STOP_WORDS = setOf(
            "what", "which", "where", "when", "who", "how", "why",
            "is", "are", "was", "were", "be", "been", "being",
            "the", "a", "an", "to", "at", "in", "on", "of", "for", "from", "with",
            "best", "good", "find", "get", "can", "do", "does", "did", "should",
            "i", "me", "my", "you", "your", "it", "this", "that", "there",
        )
        val ORE_WORDS = listOf("ore", "gold", "copper", "iron", "iridium")
        val MINE_WORDS = listOf("mine", "cave", "floor", "level", "cavern")
        val GIFT_WORDS = listOf("love", "gift", "favorite")
    }
}

/**
 * The parts of Swift's `String` the search depends on, where Java's differ: a Swift character is a grapheme
 * cluster, `lowercased()` maps each code point by itself (no Greek final sigma), and canonically equivalent texts
 * are equal (hence NFC).
 */
internal object SwiftText {
    fun lowercased(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            // The one code point whose unconditional lower case is two.
            if (codePoint == 0x130) out.append("i\u0307") else out.appendCodePoint(Character.toLowerCase(codePoint))
            i += Character.charCount(codePoint)
        }
        return Normalizer.normalize(out, Normalizer.Form.NFC)
    }

    inline fun forEachCharacter(text: String, action: (start: Int, end: Int) -> Unit) {
        val boundaries = BreakIterator.getCharacterInstance(Locale.ROOT)
        boundaries.setText(text)
        var start = boundaries.first()
        var end = boundaries.next()
        while (end != BreakIterator.DONE) {
            action(start, end)
            start = end
            end = boundaries.next()
        }
    }

    /** Swift's `count`. */
    fun length(text: String): Int {
        var count = 0
        forEachCharacter(text) { _, _ -> count++ }
        return count
    }

    /** Swift's `Character.isLetter || isNumber`, asked of the character's first code point. */
    fun isLetterOrNumber(codePoint: Int): Boolean =
        Character.isAlphabetic(codePoint) || when (Character.getType(codePoint).toByte()) {
            Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
            else -> false
        }

    /** Swift's `contains`: [needle] counts only where it covers whole characters of [text]. */
    fun contains(text: String, needle: String): Boolean {
        var at = text.indexOf(needle)
        if (at < 0) return false
        val boundaries = BreakIterator.getCharacterInstance(Locale.ROOT)
        boundaries.setText(text)
        while (at >= 0) {
            if (boundaries.isBoundary(at) && boundaries.isBoundary(at + needle.length)) return true
            at = text.indexOf(needle, at + 1)
        }
        return false
    }
}
