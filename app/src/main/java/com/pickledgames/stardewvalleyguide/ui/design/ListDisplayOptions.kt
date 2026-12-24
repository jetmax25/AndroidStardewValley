package com.pickledgames.stardewvalleyguide.ui.design

import android.content.Context
import android.content.SharedPreferences
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import org.json.JSONException
import org.json.JSONObject

/**
 * A list's order: iOS `ListDisplayOptions.Sort` (`Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptions.swift`
 * at `034ccf35`). [raw] is the value iOS persists and [ListDisplayOptionsStore] writes (`"inGame"`, `"alphabetical"`):
 * never change it. What a list *calls* its in-game order is the menu's [ListDisplayOptionsMenu.InGameSort]; the stored
 * value stays [IN_GAME] whatever it is called.
 *
 * Moved here from `villagers/CalendarSort.kt` (ASV-164) by ASV-165 so the design layer imports no feature package;
 * `villagers.ListSort` is a typealias of this type.
 */
enum class ListSort(val raw: String) {
    IN_GAME("inGame"),
    ALPHABETICAL("alphabetical"),
    ;

    companion object {
        /** The sort persisted as [raw], or null for a value this build does not know. */
        fun fromRaw(raw: String): ListSort? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * How one list sorts and what it shows: iOS `ListDisplayOptions`. A view preference: it belongs to the device, not to
 * a farm, and never touches saved progress (outside D10).
 *
 * The defaults change nothing for an existing user: every row stays until they choose.
 *
 * [extras] are choices a feature keeps with its list, as raw strings the design layer never reads (Villagers'
 * `romance`, a tracker's [TrackerListState.RELEVANT_NOW_EXTRA]). A value the feature no longer knows falls back to its
 * own default.
 */
data class ListDisplayOptions(
    val sort: ListSort = ListSort.IN_GAME,
    val showCompleted: Boolean = true,
    val extras: Map<String, String> = emptyMap(),
) {
    /** These options with extra [key] set to [value], or removed when [value] is null. */
    fun withExtra(key: String, value: String?): ListDisplayOptions =
        copy(extras = if (value == null) extras - key else extras + (key to value))

    /**
     * A sort of the feature's own, from [ListDisplayOptionsMenu.CustomSort], which outranks [sort] while set: iOS
     * `customSort`, stored as extra [CUSTOM_SORT_EXTRA] (the JSON keeps iOS's three fields). Choosing In-game order or
     * A–Z clears it.
     */
    val customSort: String? get() = extras[CUSTOM_SORT_EXTRA]

    /** These options with [customSort] set to [key], or cleared when [key] is null. */
    fun withCustomSort(key: String?): ListDisplayOptions = withExtra(CUSTOM_SORT_EXTRA, key)

    companion object {
        /** The `extras` key [customSort] is stored under. Persisted: never change it. iOS `customSortKey`. */
        const val CUSTOM_SORT_EXTRA: String = "listDisplayOptions.customSort"
    }
}

/**
 * [ListDisplayOptions] in `SharedPreferences`, one JSON value per list id: iOS `ListDisplayOptionsStore` (one
 * `UserDefaults` entry per list id). Two lists never share an entry, and each list's feature-owned `extras` live in
 * that same entry.
 *
 * The JSON is iOS's `JSONEncoder` form: `{"sort":"inGame","showCompleted":true,"extras":{"romance":"romanceable"}}`.
 * A saved entry's keys this build does not know are kept when it is saved again, so a newer build's field survives an
 * older build's save.
 *
 * Saved list ids (device-wide, persisted: never rename one):
 * - sprint 3: `villagers`, `gifts`, `gifts.villager`, `events`, `birthdays`, `friendship`;
 * - sprint 4: `museum`, `cooking`, `crafting`, `communityCenter.items`, `communityCenter.shopping`,
 *   `communityCenter.joja`, `fishing`, `quests`, `quests.townOrders`, `quests.qiOrders`, `secretNotes`,
 *   `extras.fishPonds`, `extras.myPonds`, `extras.books`, `extras.raccoon`;
 * - sprint 5: `monsters.goals`, `monsters.all`, `skills.mastery`, `achievements`, `equipment.weapons`,
 *   `equipment.rings`, `equipment.boots`, `equipment.hats`, `equipment.trinkets` (`EquipmentCollection.listId`),
 *   `perfection.stardrops`, `perfection.shipping`. Compare weapons saves none.
 * - sprint 6 (recorded by ASV-400 before the screens, sprint-6a README decision 4): `crops` (its extras `order`,
 *   `tooLate`, `giant`, `regrowing`), `crops.plantings`, `notes.todos`, `notes.notes`; sprint 6b's
 *   `artisan.machines`, `animals.chores`, `animals.roster`, `buildings`.
 * - sprint 7 (recorded by ASV-500 before the screens, iOS `static let listID`): `calendar` (its extras
 *   `filter.<kind>`), `calendar.festivals` (its extra `hidePast`), `shops`, `shops.stock`, `island.walnuts`,
 *   `island.parrotUnlocks`, `island.fieldOffice`, `island.journalScraps`, `caveGuide.floors`, `caveGuide.treasure`,
 *   `caveGuide.prep`, `caveGuide.qiTargets`, `caveGuide.volcano`, `caveGuide.forge`, `caveGuide.secretAreas`. The Map
 *   saves none (iOS gate G4).
 *
 * Each is its model's `LIST_ID` (or `listId(…)`); a new list adds its id here.
 */
class ListDisplayOptionsStore(private val preferences: SharedPreferences) {

    /**
     * The saved options for [listId]. A list never saved, or an entry that no longer decodes (not JSON, a field
     * missing or of the wrong type, a sort this build does not know), gets [fallback], the list's own defaults: a
     * broken view preference must not be able to hide rows or stop a list opening. A saved entry is returned as saved,
     * whatever [fallback] is.
     */
    fun options(listId: String, fallback: ListDisplayOptions = ListDisplayOptions()): ListDisplayOptions {
        val json = preferences.getString(listId, null) ?: return fallback
        return decode(json) ?: fallback
    }

    /** Saves [options] as [listId]'s entry, keeping any key of the old entry this build does not know. */
    fun save(options: ListDisplayOptions, listId: String) {
        val entry = preferences.getString(listId, null)?.let(::parseObject) ?: JSONObject()
        entry.put(SORT, options.sort.raw)
        entry.put(SHOW_COMPLETED, options.showCompleted)
        entry.put(EXTRAS, JSONObject(options.extras.toSortedMap()))
        preferences.edit().putString(listId, entry.toString()).apply()
    }

    /**
     * [listId]'s options now and after every save to that entry (by any store on the same preferences), read by the
     * same rule as [options]. A save to another list emits nothing.
     */
    fun observe(listId: String, fallback: ListDisplayOptions = ListDisplayOptions()): Flow<ListDisplayOptions> =
        callbackFlow {
            trySend(options(listId, fallback))
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
                if (changed == listId) trySend(options(listId, fallback))
            }
            preferences.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
        }.distinctUntilChanged()

    companion object {
        /** The preferences file holding every list's entry, keyed by list id. Persisted: never change it. */
        const val PREFERENCES_NAME = "list_display_options"

        // iOS `ListDisplayOptions` coding keys. Persisted: never change them.
        private const val SORT = "sort"
        private const val SHOW_COMPLETED = "showCompleted"
        private const val EXTRAS = "extras"

        /** The store on the app's own [PREFERENCES_NAME] file. */
        fun create(context: Context): ListDisplayOptionsStore =
            ListDisplayOptionsStore(context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE))

        private fun parseObject(json: String): JSONObject? =
            try {
                JSONObject(json)
            } catch (_: JSONException) {
                null
            }

        /** iOS's synthesized `Decodable`: every field present and of its type, or nothing. */
        internal fun decode(json: String): ListDisplayOptions? {
            val entry = parseObject(json) ?: return null
            val sort = (entry.opt(SORT) as? String)?.let(ListSort::fromRaw) ?: return null
            val showCompleted = entry.opt(SHOW_COMPLETED) as? Boolean ?: return null
            val extrasObject = entry.opt(EXTRAS) as? JSONObject ?: return null
            val extras = buildMap {
                for (key in extrasObject.keys()) {
                    put(key, extrasObject.opt(key) as? String ?: return null)
                }
            }
            return ListDisplayOptions(sort, showCompleted, extras)
        }
    }
}

/**
 * The tracker lists' "Relevant now" choice, stored as an extra of the list's one [ListDisplayOptions] entry: iOS
 * `TrackerListState` (`Patterns/List/Tracker/TrackerListState.swift`). The extra is [RELEVANT_NOW_OFF] when off and
 * absent when on (the default). The rest of iOS `TrackerListState` is ported beside it: the rows half is
 * [TrackerListRules], the menu [trackerMenu] and the empty state's way out [trackerResolve] (ASV-241, `TrackerList.kt`);
 * the screen is [StardewTrackerList] (ASV-242). The trackers that can save this extra today (rows with a relevance) are
 * `quests`, `quests.townOrders`, `quests.qiOrders`, `secretNotes`, `extras.myPonds`, `extras.books` and `extras.raccoon`;
 * `extras.fishPonds` is on [trackerMenu] too, but its rows have no relevance, so it never offers the section.
 */
object TrackerListState {
    /** The `extras` key for "Relevant now". Persisted: never change it. iOS `relevantNowExtra`. */
    const val RELEVANT_NOW_EXTRA: String = "relevantNow"

    /** Its value when off. Persisted: never change it. iOS `relevantNowOff`. */
    const val RELEVANT_NOW_OFF: String = "off"

    /** The section's stable key (never localized). iOS `relevantNowSectionTitle`. */
    const val RELEVANT_NOW_SECTION_KEY: String = "Relevant now"

    /** The section's words. iOS `relevantNowTitle`. */
    val RELEVANT_NOW_TITLE: String get() = tr("Relevant now")

    /** The default choice's words. iOS `relevantNowOnTitle`. */
    val RELEVANT_NOW_ON_TITLE: String get() = tr("Relevant now")

    /** The other choice's words. iOS `relevantNowOffTitle`. */
    val RELEVANT_NOW_OFF_TITLE: String get() = tr("Show all")

    /** "Relevant now" is on unless [options] say [RELEVANT_NOW_OFF]. iOS `relevantNow`. */
    fun relevantNow(options: ListDisplayOptions): Boolean = options.extras[RELEVANT_NOW_EXTRA] != RELEVANT_NOW_OFF

    /**
     * The "Relevant now" section for [menu], its default ("Relevant now") first: what iOS `makeMenu` adds to the
     * feature's sections while some row has a relevance.
     */
    fun relevantNowSection(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Section {
        val on = relevantNow(menu.options.value)
        return ListDisplayOptionsMenu.Section(
            key = RELEVANT_NOW_SECTION_KEY,
            title = RELEVANT_NOW_TITLE,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(RELEVANT_NOW_ON_TITLE, isOn = on, isDefault = true) {
                    menu.update { it.withExtra(RELEVANT_NOW_EXTRA, null) }
                },
                ListDisplayOptionsMenu.Choice(RELEVANT_NOW_OFF_TITLE, isOn = !on) {
                    menu.update { it.withExtra(RELEVANT_NOW_EXTRA, RELEVANT_NOW_OFF) }
                },
            ),
        )
    }
}
