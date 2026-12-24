package com.pickledgames.stardewvalleyguide.search

import com.pickledgames.stardewvalleyguide.l10n.trnc
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * What a search result is. Port of iOS `GDSearchKind`
 * (`Packages/GuideData/Sources/GuideData/GDSearch.swift` at `034ccf35`): the same 17 cases,
 * in the same order, with the iOS raw values (entity ids are `"<rawValue>:<row id>"`).
 */
enum class SearchKind(val rawValue: String) {
    ITEM("item"),
    VILLAGER("villager"),
    BUNDLE("bundle"),
    RECIPE("recipe"),
    MUSEUM("museum"),
    MONSTER("monster"),
    FESTIVAL("festival"),
    MACHINE("machine"),
    ANIMAL("animal"),
    CRAFTING("crafting"),
    UPGRADE("upgrade"),
    QUEST("quest"),
    SECRET_NOTE("secretNote"),
    SKILL("skill"),
    SHOP("shop"),
    ACHIEVEMENT("achievement"),
    HEART_EVENT("heartEvent"),
    ;

    companion object {
        fun fromRawValue(rawValue: String): SearchKind? = entries.firstOrNull { it.rawValue == rawValue }
    }
}

/**
 * One searchable thing (iOS `GDSearchEntity`). [title] is the entity's own name; [keywords]
 * match after the title and are never shown. [itemId] is set when the entity's screen is an
 * item's, so a recipe or museum entry and its item make one row.
 *
 * [title], [subtitle] and [keywords] are English: matched, ordered and routed by. Where the app's words are part of
 * what a row shows, [drawnTitle] or [drawnSubtitle] says how to draw it in the app's language (ASV-661).
 */
data class SearchEntity(
    /** Unique across every provider: `"<kind>:<row id>"`. */
    val id: String,
    val kind: SearchKind,
    val title: String,
    val subtitle: String?,
    val keywords: List<String>,
    val itemId: String?,
    val drawnTitle: DrawnText? = null,
    val drawnSubtitle: DrawnText? = null,
) {
    /** [title] as drawn: translated on each read. */
    val shownTitle: String get() = drawnTitle?.draw() ?: title

    /** [subtitle] as drawn: translated on each read. */
    val shownSubtitle: String? get() = drawnSubtitle?.draw() ?: subtitle
}

/**
 * A row's words as data, translated only when drawn, never stored translated and never matched. A part that is itself a
 * [DrawnText] is translated too; any other part (guide data, a number) is drawn as it is.
 */
sealed interface DrawnText {
    fun draw(): String

    /** [key], an English catalog key marked with `L`, filled with [args]. */
    data class Key(val key: String, val args: List<Any> = emptyList()) : DrawnText {
        override fun draw(): String = tr(key, *args.map(::drawnPart).toTypedArray())
    }

    /** "Abigail: 4 hearts". */
    data class Hearts(val villager: String, val hearts: Int) : DrawnText {
        override fun draw(): String =
            trnc("EventsFeature", hearts, "%@: %lld heart", "%@: %lld hearts", villager, hearts)
    }

    data class Joined(val parts: List<Any>, val separator: String) : DrawnText {
        override fun draw(): String = parts.joinToString(separator) { drawnPart(it).toString() }
    }
}

private fun drawnPart(part: Any): Any = if (part is DrawnText) part.draw() else part

/** A row of `Synonyms.json`: a query word and what else to search for when it is typed. */
data class Synonym(val term: String, val expansions: List<String>)

/**
 * Registers entities with global search (iOS `SearchEntityProviding`). The app gathers every
 * provider and hands their entities to the search screen, so a feature adds its entities
 * without depending on search.
 */
fun interface SearchEntityProvider {
    suspend fun searchEntities(): List<SearchEntity>
}
