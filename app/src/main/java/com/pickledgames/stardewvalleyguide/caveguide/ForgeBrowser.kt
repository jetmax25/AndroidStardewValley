package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import java.text.Collator
import java.util.Locale

/**
 * The `ForgeEnchantments` table, filterable by what an enchantment applies to and searchable by name (iOS
 * `ForgeBrowser`, `Packages/CaveGuideFeature/Sources/CaveGuideFeature/ForgeBrowser.swift:1-52` at `034ccf35`). Pure:
 * the table in, filtered entries out.
 *
 * [itemName] names the cost items (e.g. the item table's name lookup); it is read once, here.
 */
class ForgeBrowser(enchantments: List<ForgeEnchantment>, itemName: (String) -> String? = { null }) {
    /** One cost line: an item and how many. [name] is the item's name, or its raw id when the lookup has none. */
    data class CostLine(val itemId: String, val name: String, val quantity: Int)

    data class Entry(val enchantment: ForgeEnchantment, val costLines: List<CostLine>) {
        val id: String get() = enchantment.id
    }

    /** Every entry, by name (case-insensitive, like the secret-area checklist's A–Z), then id. */
    val entries: List<Entry> = enchantments
        .map { enchantment ->
            Entry(enchantment, enchantment.cost.map { CostLine(it.itemId, itemName(it.itemId) ?: it.itemId, it.quantity) })
        }
        .sortedWith(CaveNameOrder.comparator({ it.enchantment.name }, { it.id }))

    /**
     * Entries whose `appliesTo` contains [appliesTo] (all when null) and whose name contains [search] (case- and
     * diacritic-insensitive, as every list's search: [StardewListSearch]; blank = no search), in [entries] order.
     */
    fun entries(appliesTo: ForgeTarget? = null, search: String = ""): List<Entry> {
        val query = StardewListSearch(search)
        return entries.filter { entry ->
            (appliesTo == null || appliesTo in entry.enchantment.appliesTo) && query.matches(entry.enchantment.name)
        }
    }
}

/**
 * The Cave Guide's A–Z: iOS `localizedCaseInsensitiveCompare` on the name, then the id on a tie. A [Collator] for
 * [Locale.US] at secondary strength ignores case and keeps accents. A collator is not thread-safe: one per comparator.
 *
 * iOS's compare follows the device locale; this port fixes [Locale.US] (ASV-575 Scope), which gives the same order on
 * every shipped name. JVM tests run the JDK's collator, devices Android's ICU one.
 */
internal object CaveNameOrder {
    fun <T> comparator(name: (T) -> String, id: (T) -> String): Comparator<T> {
        val collator = Collator.getInstance(Locale.US).apply { strength = Collator.SECONDARY }
        return Comparator<T> { lhs, rhs -> collator.compare(name(lhs), name(rhs)) }.thenBy(id)
    }
}
