package com.pickledgames.stardewvalleyguide.assistant

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemUse
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Guide Search": a port of iOS `RetrievalAssistantEngine` (`AssistantEngine.swift:33-111` at `034ccf35`). No model and
 * no network. Two differences from iOS: [LostTopics], and the passages are cleaned as they are shown ([PassageText]).
 *
 * [bundle] is the app's one [KnowledgeBundle]; everything runs on [dispatcher], off the main thread.
 */
class RetrievalEngine(
    private val bundle: KnowledgeBundle,
    private val guideData: GuideData,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : AssistantEngine {
    override val displayName: String get() = tr("Guide Search")

    override suspend fun respond(question: String): AssistantReplyPayload = withContext(dispatcher) {
        val structured = structuredAnswer(question)
        if (structured == null && isLostTopic(question)) return@withContext AssistantReplyPayload(noResult())

        val search = bundle.search()
        val hits = search.search(question, limit = HITS)
        val citations = hits.map { AssistantCitation(it.chunk.id, heading(it.chunk), it.chunk.sourcePath) }
        val links = hits.flatMap { it.chunk.entitySlugs }
            .distinct()
            .mapNotNull { slug -> search.route(slug)?.let { AssistantLink(slug, it.displayName, it.destination) } }
            .take(MAX_LINKS)

        val body = listOfNotNull(structured, compose(hits).ifEmpty { null }).joinToString("\n\n")
            .ifEmpty { noResult() }
        AssistantReplyPayload(body, citations, links)
    }

    private fun noResult(): String =
        tr("I couldn't find anything in the bundled guides for that. Try asking about villagers, crops, fish, bundles, or a game system like the mines or community center.")

    private suspend fun isLostTopic(question: String): Boolean {
        val graph = guideData.itemGraph()
        return LostTopics.matches(question) { graph.itemNamed(it) != null }
    }

    /** The mining fact, else the loved gifts of the first villager, in name order, whom the question names. */
    private suspend fun structuredAnswer(question: String): String? {
        GuideKnowledgeFacts.structuredAnswer(question)?.let { return it }

        val q = SwiftText.lowercased(question)
        if (GIFT_WORDS.none { SwiftText.contains(q, it) }) return null
        val names = guideData.villagers().rows.map { it.name }.sorted()
        for (name in names) {
            if (!SwiftText.contains(q, SwiftText.lowercased(name))) continue
            val loved = AssistantFacts.lovedGiftItems(guideData.itemGraph(), name)
            if (loved.isEmpty()) continue
            return tr("%@ loves: %@.", name, loved.joinToString(", ") { it.name })
        }
        return null
    }

    /** iOS's first three hits; one with nothing readable left is left out, and none takes its place. */
    private fun compose(hits: List<KnowledgeSearchResult>): String =
        hits.take(COMPOSED_HITS).mapNotNull { hit ->
            val text = PassageText.shown(hit.chunk.body, SNIPPET)
            if (text.isEmpty()) return@mapNotNull null
            // A passage that opens with a bullet starts its list on a line of its own.
            val gap = if (text.startsWith("• ")) "\n" else " "
            "• ${heading(hit.chunk)}:$gap$text"
        }.joinToString("\n\n")

    /** Some headings are wiki markup too. */
    private fun heading(chunk: KnowledgeChunk): String =
        PassageText.clean(chunk.displayHeading).ifEmpty { chunk.title }

    private companion object {
        const val HITS = 6
        const val MAX_LINKS = 5
        const val COMPOSED_HITS = 3
        const val SNIPPET = 420
        val GIFT_WORDS = listOf("love", "gift", "favorite")
    }
}

/**
 * An intended difference from iOS (ruled by a 3-agent jury, ASV-681): the Android corpus leaves out three guides, so
 * for these topics keyword search returns unrelated passages. A question on one, with no structured answer, gets the
 * no-result sentence. Whole words only; matching is English. "First day of spring" needs no entry: [TodayIntent]
 * answers it.
 *
 * Narrowed where the search does answer: a question about a book; money from a named item; and anything "after" a house
 * upgrade, which asks about something else.
 */
internal object LostTopics {
    fun matches(question: String, isItem: (String) -> Boolean): Boolean {
        val words = TodayIntent.words(question)
        fun any(vararg options: String) = options.any { it in words }
        if (any("book", "books")) return false

        val money = "money" in words && any("make", "makes", "making", "earn", "earns", "earning", "early") && !namesItem(words, isItem)
        val house = any("house", "farmhouse") && any("upgrade", "upgrades") && any("cost", "price", "much") &&
            "after" !in words
        return money ||
            house ||
            "flower" in words && "dance" in words && any("when", "date", "day") ||
            stardrops(words) ||
            any("fector", "fectors")
    }

    /** Whether some run of [words] is an item's name. */
    private fun namesItem(words: List<String>, isItem: (String) -> Boolean): Boolean =
        words.indices.any { from ->
            (from + 1..words.size).any { to -> isItem(words.subList(from, to).joinToString(" ")) }
        }

    /** The stardrops one can collect: not the Stardrop Saloon, and not the item Stardrop Tea. */
    private fun stardrops(words: List<String>): Boolean {
        if ("saloon" in words) return false
        if ("stardrops" in words) return true
        val asked = "where" in words || "all" in words || "get" in words
        return asked && words.indices.any { words[it] == "stardrop" && words.getOrNull(it + 1) != "tea" }
    }
}

/** The item facts of iOS `StructuredFactService`, over the item graph. */
object AssistantFacts {
    /** The items [villager] loves, A–Z. */
    fun lovedGiftItems(graph: ItemGraph, villager: String): List<ItemRow> = graph.lovedGiftItems(villager)

    /** What the item is needed for: bundles and recipes only. */
    fun neededFor(graph: ItemGraph, id: String): List<ItemUse> =
        graph.neededFor(id).filter { it.kind == ItemUse.Kind.BUNDLE || it.kind == ItemUse.Kind.RECIPE }

    /** Whether a source gives the item in [season] (a source with no seasons gives it in all of them). */
    fun isObtainable(graph: ItemGraph, id: String, season: Season): Boolean = graph.sources(id, season).isNotEmpty()

    /** Every item with a source in [season], in the graph's order. */
    fun obtainableIn(graph: ItemGraph, season: Season): List<ItemRow> =
        graph.allItems.filter { isObtainable(graph, it.id, season) }
}
