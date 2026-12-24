package com.pickledgames.stardewvalleyguide.assistant

import com.pickledgames.stardewvalleyguide.farm.Season

// The assistant's plain values: iOS `AssistantModels.swift`, `AssistantTodayContext.swift` and
// `AppDestination+Routes.swift` at `034ccf35`. The chat's message type belongs to the screen (ASV-682).

data class AssistantCitation(val id: String, val title: String, val sourcePath: String)

data class AssistantLink(val id: String, val label: String, val destination: AppDestination)

/** An answer. Its text is in the language it was made in: show it, never store it. */
data class AssistantReplyPayload(
    val answer: String,
    val citations: List<AssistantCitation> = emptyList(),
    val links: List<AssistantLink> = emptyList(),
)

interface AssistantEngine {
    val displayName: String

    suspend fun respond(question: String): AssistantReplyPayload
}

/** The item and villager destinations, typed in one place (iOS `AppDestination+Routes.swift`). */
object AssistantDestinations {
    private const val ITEM_TAB = "item"
    private const val ITEM_ARG = "Item"
    private const val VILLAGER_TAB = "villager"
    private const val VILLAGER_ARG = "Villager"

    fun item(id: String): AppDestination = AppDestination(ITEM_TAB, 0, mapOf(ITEM_ARG to id))

    fun villager(name: String): AppDestination = AppDestination(VILLAGER_TAB, 0, mapOf(VILLAGER_ARG to name))

    /** The item id of an item link; null for any other destination, or an item link with no id. */
    fun itemId(destination: AppDestination): String? =
        destination.navArgs[ITEM_ARG]?.takeIf {
            destination.outerTab == ITEM_TAB && destination.innerTab == 0 && it.isNotEmpty()
        }
}

/** What the assistant knows about the current farm's day. The season is the farm's, never the device's date. */
data class AssistantTodayContext(
    val farmName: String,
    val day: Int,
    val season: Season,
    val year: Int,
    val birthdays: List<Birthday>,
    /** Villagers around today with no gift logged this week. */
    val notGiftedThisWeek: List<String>,
    /** Overdue first, then due today, then the rest of the open to-dos. */
    val todos: List<Todo>,
    val bundleItems: List<BundleItem>,
) {
    /** An item with its stable id (the item graph's), so a link can open it. */
    data class Item(val id: String, val name: String)

    data class Birthday(val name: String, val lovedGifts: List<Item>)

    data class Todo(val title: String, val isOverdue: Boolean, val isDueToday: Boolean, val linkedItem: Item?)

    /** A bundle item still needed and obtainable this season; [isFish] when fishing gives it this season. */
    data class BundleItem(val item: Item, val bundleName: String, val isFish: Boolean)

    /** "Spring 4, Year 2": English, as iOS leaves it. */
    val dateText: String get() = "${season.displayName} $day, Year $year"
}
