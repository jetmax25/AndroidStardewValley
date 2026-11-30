package com.pickledgames.stardewvalleyguide.search

import java.text.BreakIterator

/**
 * What a query found: at most [SearchEngine.RESULT_LIMIT] entities, best first, grouped by
 * kind. A group sits where its best entity ranks, so the first row is the best match.
 */
data class SearchResults(val groups: List<Group>) {
    data class Group(val kind: SearchKind, val entities: List<SearchEntity>)

    val entities: List<SearchEntity> get() = groups.flatMap { it.entities }
    val isEmpty: Boolean get() = groups.isEmpty()
}

/**
 * The in-memory index and its query. Built once; any thread may read it.
 *
 * Port of iOS `SearchEngine` (`Packages/SearchFeature/Sources/SearchFeature/SearchEngine.swift`
 * at `034ccf35`), line for line.
 *
 * Cost is bounded by what a query can ask, not by how much it was pasted: only the first
 * [MAX_QUERY_CHARACTERS] characters are read and the first [MAX_QUERY_TERMS] words searched,
 * and [MAX_VARIANTS] synonym rewrites are tried. Only words the user typed are fuzzy-matched:
 * an expansion is the app's own spelling, so it has no typo to forgive. Fuzzy matching
 * compares a term with distinct words rather than with entities, so a word shared by a
 * thousand names costs one comparison, and it only reaches words whose length and letters
 * leave the distance in range, by [FuzzyTerm]'s bit-vector method.
 *
 * Words are held as Latin-1 strings of their UTF-8 bytes: one char per byte, so equality,
 * hashing, prefixes and `compareTo` (unsigned per char) behave as iOS's `[UInt8]` keys do.
 *
 * Decisions (iOS SVG-125):
 * - Edit distance is plain Levenshtein, so a swapped pair of letters costs 2.
 * - Fuzzy matches whole words: no term matches a word's prefix with a typo in it.
 * - The 50 is a limit on rows, not per kind: a broad query shows the best 50 overall.
 * - A recipe or museum entry is its item's row, not a second row beside it: both open one
 *   screen. The more specific kind is the one shown.
 */
class SearchEngine(entities: List<SearchEntity>, synonyms: List<Synonym>) {

    /** A copy, as iOS's value-type array is: a caller changing its list later cannot change the index. */
    private val entities: List<SearchEntity> = entities.toList()

    /** Best first. Everything else in the sort key only breaks ties inside a tier. */
    private enum class Tier { EXACT, PREFIX, TOKEN_PREFIX_TITLE, TOKEN_PREFIX_KEYWORD, FUZZY_TITLE, FUZZY_KEYWORD }

    private class Word(val key: String, val bytes: ByteArray, val postings: IntArray)

    /** The words of one length, packed for the fuzzy scan: [bytes] holds them end to end. */
    private class WordRun(val bytes: ByteArray, val letters: IntArray, val wordIndexes: IntArray)

    /** Each entity's title in normalised spelling, words joined by a space. */
    private val titleKeys: Array<String> = Array(entities.size) { joined(tokens(entities[it].title)) }

    /**
     * Each entity's place in the display order of equal matches: shorter titles first, then
     * by title, the specific kind before [SearchKind.ITEM].
     */
    private val tieBreaks: IntArray

    /** Distinct words, sorted, so a prefix is a range. */
    private val words: Array<Word>

    /** `wordRuns[n]` is the words of `n` bytes. */
    private val wordRuns: Array<WordRun>

    private val synonyms: Map<String, List<List<String>>>

    val entityCount: Int get() = entities.size

    init {
        val order = entities.indices.sortedWith { lhs, rhs ->
            val left = titleKeys[lhs]
            val right = titleKeys[rhs]
            when {
                left.length != right.length -> left.length.compareTo(right.length)
                left != right -> left.compareTo(right)
                else -> specificity(entities[lhs].kind).compareTo(specificity(entities[rhs].kind))
            }
        }
        tieBreaks = IntArray(entities.size)
        order.forEachIndexed { place, index -> tieBreaks[index] = place }

        val postings = HashMap<String, MutableList<Int>>()
        entities.forEachIndexed { index, entity ->
            for (word in tokens(entity.title).toSet()) {
                postings.getOrPut(word) { mutableListOf() }.add(index shl 1)
            }
            for (word in entity.keywords.flatMap(::tokens).toSet()) {
                postings.getOrPut(word) { mutableListOf() }.add((index shl 1) or 1)
            }
        }
        val sorted = postings.keys.sorted()
        words = Array(sorted.size) { index ->
            val key = sorted[index]
            Word(key, key.toByteArray(Charsets.ISO_8859_1), postings.getValue(key).toIntArray())
        }

        val runCount = (sorted.maxOfOrNull { it.length } ?: 0) + 1
        val runBytes = Array(runCount) { java.io.ByteArrayOutputStream() }
        val runLetters = Array(runCount) { mutableListOf<Int>() }
        val runIndexes = Array(runCount) { mutableListOf<Int>() }
        words.forEachIndexed { index, word ->
            val length = word.bytes.size
            runBytes[length].write(word.bytes)
            runLetters[length].add(letters(word.bytes, 0, length))
            runIndexes[length].add(index)
        }
        wordRuns = Array(runCount) {
            WordRun(runBytes[it].toByteArray(), runLetters[it].toIntArray(), runIndexes[it].toIntArray())
        }

        val table = HashMap<String, MutableList<List<String>>>()
        for (synonym in synonyms) {
            val term = joined(tokens(synonym.term))
            if (term.isEmpty()) continue
            val expansions = synonym.expansions.map(::tokens).filter { it.isNotEmpty() }
            table.getOrPut(term) { mutableListOf() }.addAll(expansions)
        }
        this.synonyms = table
    }

    fun search(query: String): SearchResults {
        val terms = tokens(prefixCharacters(query, MAX_QUERY_CHARACTERS)).take(MAX_QUERY_TERMS)
        if (terms.isEmpty()) return SearchResults(emptyList())

        val typed = terms.toSet()
        val termMatches = HashMap<String, ByteArray>()
        val best = LongArray(entities.size) { Long.MAX_VALUE }
        for ((variantIndex, variant) in variants(terms).withIndex()) {
            val key = joined(variant)
            val scores = IntArray(entities.size)
            val anyFuzzy = BooleanArray(entities.size)
            val anyKeyword = BooleanArray(entities.size)
            for (term in variant) {
                val matches = termMatches.getOrPut(term) { match(term, fuzzy = term in typed) }
                for (index in entities.indices) {
                    val found = matches[index].toInt()
                    if (found == MATCH_NONE) {
                        scores[index] = NO_SCORE
                    } else if (scores[index] != NO_SCORE) {
                        scores[index] += found
                        if (isFuzzy(found)) anyFuzzy[index] = true
                        if (isKeyword(found)) anyKeyword[index] = true
                    }
                }
            }
            for (index in entities.indices) {
                if (scores[index] == NO_SCORE) continue
                val tier = tier(index, key, anyFuzzy[index], anyKeyword[index])
                val rank = (tier.ordinal.toLong() shl 56) or
                    (minOf(scores[index], 0xFFFF).toLong() shl 40) or
                    (variantIndex.toLong() shl 32) or
                    (tieBreaks[index].toLong() and 0xFFFFFFFFL)
                if (rank < best[index]) best[index] = rank
            }
        }

        val ranked = entities.indices.filter { best[it] != Long.MAX_VALUE }.sortedBy { best[it] }
        return group(ranked)
    }

    // Query

    /** The literal query, then each synonym rewrite: one term replaced, or the whole query. */
    private fun variants(terms: List<String>): List<List<String>> {
        val variants = mutableListOf(terms)
        if (terms.size > 1) {
            synonyms[joined(terms)]?.let { variants.addAll(it) }
        }
        terms.forEachIndexed { index, term ->
            for (expansion in synonyms[term].orEmpty()) {
                variants.add(terms.subList(0, index) + expansion + terms.subList(index + 1, terms.size))
            }
        }
        return variants.take(MAX_VARIANTS)
    }

    /** One byte per entity: the best way [term] meets it. */
    private fun match(term: String, fuzzy: Boolean): ByteArray {
        val matches = ByteArray(entities.size)

        fun record(word: Word, title: Int, keyword: Int) {
            for (posting in word.postings) {
                val index = posting shr 1
                val found = if (posting and 1 == 0) title else keyword
                val current = matches[index].toInt()
                if (current == MATCH_NONE || found < current) matches[index] = found.toByte()
            }
        }

        var index = firstWord(term)
        while (index < words.size && words[index].key.startsWith(term)) {
            val exact = words[index].key.length == term.length
            record(
                words[index],
                title = if (exact) TITLE_EXACT else TITLE_PREFIX,
                keyword = if (exact) KEYWORD_EXACT else KEYWORD_PREFIX,
            )
            index += 1
        }

        val termBytes = term.toByteArray(Charsets.ISO_8859_1)
        val limit = FuzzyRule.allowedEdits(termBytes.size)
        if (!fuzzy || limit <= 0) return matches
        val fuzzyTerm = FuzzyTerm.of(termBytes) ?: return matches
        val termLetters = letters(termBytes, 0, termBytes.size)
        val shortest = maxOf(1, termBytes.size - limit)
        val longest = minOf(wordRuns.size - 1, termBytes.size + limit)
        if (shortest > longest) return matches
        for (length in shortest..longest) {
            val run = wordRuns[length]
            for (position in run.letters.indices) {
                // One edit changes at most two letters of the set.
                if (Integer.bitCount(run.letters[position] xor termLetters) > 2 * limit) continue
                val distance = fuzzyTerm.distance(run.bytes, position * length, length)
                if (distance <= 0 || distance > limit) continue
                record(
                    words[run.wordIndexes[position]],
                    title = if (distance == 1) TITLE_ONE_EDIT else TITLE_TWO_EDITS,
                    keyword = if (distance == 1) KEYWORD_ONE_EDIT else KEYWORD_TWO_EDITS,
                )
            }
        }
        return matches
    }

    private fun firstWord(term: String): Int {
        var low = 0
        var high = words.size
        while (low < high) {
            val middle = (low + high) / 2
            if (words[middle].key < term) low = middle + 1 else high = middle
        }
        return low
    }

    private fun tier(index: Int, key: String, fuzzy: Boolean, keyword: Boolean): Tier {
        val title = titleKeys[index]
        if (title == key) return Tier.EXACT
        if (title.startsWith(key)) return Tier.PREFIX
        return when {
            !fuzzy && !keyword -> Tier.TOKEN_PREFIX_TITLE
            !fuzzy && keyword -> Tier.TOKEN_PREFIX_KEYWORD
            fuzzy && !keyword -> Tier.FUZZY_TITLE
            else -> Tier.FUZZY_KEYWORD
        }
    }

    /** The best [RESULT_LIMIT] rows, one per screen, grouped by kind in rank order. */
    private fun group(ranked: List<Int>): SearchResults {
        val seenItems = HashSet<String>()
        val order = mutableListOf<SearchKind>()
        val byKind = HashMap<SearchKind, MutableList<SearchEntity>>()
        var count = 0
        for (index in ranked) {
            if (count >= RESULT_LIMIT) break
            val entity = entities[index]
            val itemId = entity.itemId
            if (itemId != null && !seenItems.add(itemId)) continue
            if (entity.kind !in byKind) order.add(entity.kind)
            byKind.getOrPut(entity.kind) { mutableListOf() }.add(entity)
            count += 1
        }
        return SearchResults(order.map { SearchResults.Group(it, byKind.getValue(it)) })
    }

    companion object {
        const val RESULT_LIMIT = 50
        const val MAX_QUERY_CHARACTERS = 128
        const val MAX_QUERY_TERMS = 8
        const val MAX_VARIANTS = 16

        // How one term met one entity, best first; 0 is no match.
        private const val MATCH_NONE = 0
        private const val TITLE_EXACT = 1
        private const val TITLE_PREFIX = 2
        private const val KEYWORD_EXACT = 3
        private const val KEYWORD_PREFIX = 4
        private const val TITLE_ONE_EDIT = 5
        private const val KEYWORD_ONE_EDIT = 6
        private const val TITLE_TWO_EDITS = 7
        private const val KEYWORD_TWO_EDITS = 8

        /** iOS's `UInt16.max` score: some term did not match. */
        private const val NO_SCORE = 0xFFFF

        private fun isKeyword(match: Int): Boolean = match == KEYWORD_EXACT || match == KEYWORD_PREFIX ||
            match == KEYWORD_ONE_EDIT || match == KEYWORD_TWO_EDITS

        private fun isFuzzy(match: Int): Boolean = match >= TITLE_ONE_EDIT

        /** [SearchText.tokens] as Latin-1 strings of their UTF-8 bytes. */
        private fun tokens(text: String): List<String> =
            SearchText.tokens(text).map { String(it, Charsets.ISO_8859_1) }

        private fun joined(words: List<String>): String = words.joinToString(" ")

        /**
         * The first [count] user-perceived characters of [text], as Swift's
         * `String.prefix(_:)` counts them (grapheme clusters, so an emoji family is one).
         */
        private fun prefixCharacters(text: String, count: Int): String {
            if (text.length <= count) return text
            val boundaries = BreakIterator.getCharacterInstance()
            boundaries.setText(text)
            var end = 0
            for (taken in 0 until count) {
                val next = boundaries.next()
                if (next == BreakIterator.DONE) return text
                end = next
            }
            return text.substring(0, end)
        }

        /** Which of a-z and 0-9-as-one occur in the bytes, as a set. */
        private fun letters(bytes: ByteArray, offset: Int, length: Int): Int {
            var set = 0
            for (position in offset until offset + length) {
                val letter = ((bytes[position].toInt() and 0xFF) - 0x61) and 0xFF
                set = set or (1 shl (if (letter < 26) letter else 26))
            }
            return set
        }

        /** A recipe or a museum entry says more than the item row with its name. */
        private fun specificity(kind: SearchKind): Int = when (kind) {
            SearchKind.RECIPE, SearchKind.MUSEUM -> 0
            SearchKind.VILLAGER, SearchKind.BUNDLE, SearchKind.MONSTER, SearchKind.FESTIVAL, SearchKind.MACHINE,
            SearchKind.ANIMAL, SearchKind.CRAFTING, SearchKind.UPGRADE, SearchKind.QUEST, SearchKind.SECRET_NOTE,
            SearchKind.SKILL, SearchKind.SHOP, SearchKind.ACHIEVEMENT, SearchKind.HEART_EVENT -> 1
            SearchKind.ITEM -> 2
        }
    }
}
