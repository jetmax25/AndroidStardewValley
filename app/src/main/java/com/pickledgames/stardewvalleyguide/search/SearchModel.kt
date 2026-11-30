package com.pickledgames.stardewvalleyguide.search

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
 */
data class SearchEntity(
    /** Unique across every provider: `"<kind>:<row id>"`. */
    val id: String,
    val kind: SearchKind,
    val title: String,
    val subtitle: String?,
    val keywords: List<String>,
    val itemId: String?,
)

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
