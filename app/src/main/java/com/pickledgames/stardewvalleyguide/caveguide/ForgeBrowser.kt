package com.pickledgames.stardewvalleyguide.caveguide

import android.icu.lang.UScript
import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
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

    /** Every entry, by name ([CaveNameOrder]), then id. */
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
 * The Cave Guide's one A–Z, for the Forge, the secret areas and the prep checklist: iOS
 * `localizedCaseInsensitiveCompare` on the name, then [id] on a tie (none: rows that tie keep their order).
 *
 * The rule was measured on iOS and macOS Foundation (ASV-690): case is ignored and accents are kept; spaces and
 * punctuation count and come before digits, which come before letters; digits are compared one by one ("10" before
 * "2"); "ß" is "ss". The language's rules are those of the player's first language, even one the app is not translated
 * into (a Swedish phone on the English app sorts "ö" after "z"), so this takes [L10n.playerLocale].
 *
 * The collator is `android.icu`'s, not `java.text`'s, which skips spaces and punctuation: ICU is far closer to iOS, on
 * a device and in the Robolectric tests alike (a plain JVM test cannot run it). "ß", which ICU sorts after "ss", is
 * folded. Japanese puts kana then kanji right after Latin, as iOS does; ICU's own puts them before it.
 *
 * It is not iOS's order everywhere. On 119 awkward names (ASV-690) only Chinese differed (words that differ by a Latin
 * accent can come in the other order); the review's wider run, about 2.56 million pairs, still found about 300 that
 * differ, 35 of them without "ß". A collator is not thread-safe: one per comparator, and a comparator stays on one
 * thread.
 */
internal object CaveNameOrder {
    fun <T> comparator(name: (T) -> String, id: ((T) -> String)? = null): Comparator<T> {
        val locale = L10n.playerLocale()
        val collator = Collator.getInstance(locale) as RuleBasedCollator
        collator.strength = Collator.SECONDARY
        if (locale.language == Locale.JAPANESE.language) {
            collator.setReorderCodes(UScript.LATIN, UScript.KATAKANA, UScript.HAN)
        }
        val byName = Comparator<T> { lhs, rhs -> collator.compare(folded(name(lhs)), folded(name(rhs))) }
        return if (id == null) byName else byName.thenBy(id)
    }

    private fun folded(name: String): String = name.replace("ß", "ss").replace("ẞ", "ss")
}
