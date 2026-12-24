package com.pickledgames.stardewvalleyguide.checklists.fishing

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.QualityStats
import com.pickledgames.stardewvalleyguide.guidedata.StatRow
import com.pickledgames.stardewvalleyguide.guidedata.TimeRange
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest

/**
 * One fish as the list and its detail read it: iOS `Fish` (`Packages/FishingFeature/Sources/FishingFeature/Fish.swift`
 * at `034ccf35`) over a `Fish.json` row, with the viewing player's catch folded in.
 */
data class Fish(
    /** The `Fish.json` id, which equals [itemId] (`(O)128`): the `fish` domain's entity id (ASV-008). */
    val id: String,
    val itemId: String,
    val name: String,
    val description: String,
    /** The seasons it bites in, in the game's order. */
    val seasons: List<Season>,
    /** `any`, `sunny` or `rainy`, as `Fish.json` says. */
    val weather: String?,
    /** Every catch window: Albacore and Halibut have two. */
    val times: List<TimeRange>,
    val locations: List<String>,
    val difficulty: Int,
    val fishingLevel: Int,
    val xp: Int,
    val isLegendary: Boolean,
    val behavior: String,
    val stats: QualityStats,
    val isCompleted: Boolean,
) {
    /** "Spring, Fall". iOS `seasonsDisplay`. */
    val seasonsDisplay: String get() = seasons.joinToString(", ") { FishingModel.seasonTitle(it) }

    /** Legacy's `inSunnyWeather`: a fish with no weather, or `any`, bites in both. */
    val bitesInSun: Boolean get() = weather == null || weather == ANY_WEATHER || weather == FishWeatherFilter.SUNNY.raw

    /** Legacy's `inRainyWeather`. */
    val bitesInRain: Boolean get() = weather == null || weather == ANY_WEATHER || weather == FishWeatherFilter.RAINY.raw

    companion object {
        private const val ANY_WEATHER = "any"

        /** iOS `Fish(gd:isCompleted:)`. A season `Fish.json` names that this build does not know is dropped. */
        fun of(row: FishRow, isCompleted: Boolean): Fish = Fish(
            id = row.id,
            itemId = row.itemId,
            name = row.name,
            description = row.description,
            seasons = Season.entries.filter { it.raw in row.seasons },
            weather = row.weather,
            times = row.times,
            locations = row.locations,
            difficulty = row.difficulty,
            fishingLevel = row.fishingLevel,
            xp = row.xp,
            isLegendary = row.legendary,
            behavior = row.behavior,
            stats = row.stats,
            isCompleted = isCompleted,
        )
    }
}

/** Every choice but Sort and Completed: the season (never saved) and the three stored filters. */
data class FishFilterChoices(
    /** Null is "All seasons". */
    val season: Season? = null,
    val timeOfDay: FishTimeOfDay = FishTimeOfDay.ANY,
    val location: FishLocationFilter = FishLocationFilter.ALL,
    val weather: FishWeatherFilter = FishWeatherFilter.ANY,
) {
    /** iOS `filtersActive`: a season is set, or a filter is off its default. */
    val isActive: Boolean
        get() = season != null || timeOfDay != FishTimeOfDay.ANY || location != FishLocationFilter.ALL ||
            weather != FishWeatherFilter.ANY

    fun matches(fish: Fish): Boolean =
        (season == null || season in fish.seasons) && timeOfDay.matches(fish.times) &&
            location.matches(fish.locations) && weather.matches(fish.weather)

    companion object {
        /** The stored filters in [options] (a value this build does not know is that filter's default) and [season]. */
        fun of(options: ListDisplayOptions, season: Season?): FishFilterChoices = FishFilterChoices(
            season = season,
            timeOfDay = FishTimeOfDay.fromRaw(options.extras[FishingModel.TIME_OF_DAY_EXTRA]),
            location = FishLocationFilter.fromRaw(options.extras[FishingModel.LOCATION_EXTRA]),
            weather = FishWeatherFilter.fromRaw(options.extras[FishingModel.WEATHER_EXTRA]),
        )
    }
}

/** One snapshot of the Fishing list, as iOS `FishingListViewController.reloadRows` leaves it. */
data class FishingListState(
    /** Every fish with its catch, in `Fish.json` order, before any choice. */
    val allFish: List<Fish>,
    /** What the list shows: the choices, Hide completed, the sort, then the search. */
    val fish: List<Fish>,
    /**
     * What the list says instead of rows: the filters' own state when they leave nothing, [ListEmptyState.NoMatches]
     * when the search alone does, null while a row shows.
     */
    val emptyState: ListEmptyState?,
    val options: ListDisplayOptions,
    val filters: FishFilterChoices,
    val search: String,
) {
    val shownNames: List<String> get() = fish.map { it.name }

    /** [id]'s fish whatever hides it now: the detail's read (iOS `current`). */
    fun fish(id: String): Fish? = allFish.firstOrNull { it.id == id }
}

/** A stats-block row: one quality's sell price, energy and health. */
data class FishStatRow(
    val quality: Quality,
    val price: Int,
    val energy: Int,
    val health: Int,
) {
    /** The qualities, normal first, with legacy's star art name (none for normal). */
    enum class Quality(val icon: String?) {
        NORMAL(null), SILVER("Silver_Icon"), GOLD("Gold_Icon"), IRIDIUM("Iridium_Icon_Icon")
    }

    val qualityIcon: String? get() = quality.icon
}

/** A legendary fish's location picture: the iOS asset name and what a screen reader says for it. */
data class FishPicture(val asset: String, val accessibilityLabel: String)

/** What the fish detail shows, top to bottom: iOS `FishDetailViewController`'s content, without the views. */
data class FishDetail(
    val fish: Fish,
    /** The header's line: the seasons in words ("Fall, Winter"). */
    val line: String,
    /** One line per catch window: "6:00 AM - 11:00 AM". */
    val timeLines: List<String>,
    /** "Time: 6:00 AM to 11:00 AM, 6:00 PM to 2:00 AM". */
    val timeAccessibilityLabel: String,
    /** The weathers it bites in: words and art name ("Sunny" / "Sunny"), sun first. */
    val weathers: List<Pair<String, String>>,
    /** The qualities with a price, energy and health, normal first; the others are left out. */
    val statRows: List<FishStatRow>,
    /** The places in words; "—" when there is none. */
    val locations: List<String>,
    /** A legendary fish's map and close-up (`Map_<Name>`, `<Name>_Location`); empty for any other fish. */
    val pictures: List<FishPicture>,
    /** Fishing Level, Behavior, Difficulty, XP, in that order. */
    val facts: List<Pair<String, String>>,
    /** Null when the record has none (no Description plank). */
    val description: String?,
)

/**
 * The Fishing list's logic: a port of iOS `FishingViewModel` (`FishingViewModel.swift:6-88`) and the choice half of
 * `FishingListViewController` (`:27-51`, `:139-200`) at `034ccf35`, without the views. The screen (ASV-217) keeps its
 * own search text (in its saved state, not [search]), collects [caught], [menu]'s options and [seasonFilter], builds
 * each snapshot with the companion's `state`, draws [menu] and calls [followFarmSeason] on every farm season; the
 * detail (ASV-218) reads [detail] with the live [caught] and writes through [toggle].
 *
 * - Rows are `Fish.json`; caught is the `fish` domain (entity = the `Fish.json` id, ASV-008), **per-player**: [caught]
 *   reads the viewed player's rows and re-keys on a switch ([ChecklistPlayer.viewedOn]); [toggle] asks the player when
 *   it runs ([ChecklistPlayer.forWrite], ASV-412), never the player the screen drew.
 * - The season choice starts at the farm's season and is never saved; Time of day, Location and Weather are saved as
 *   `extras` of the [LIST_ID] entry, with Sort and Completed.
 */
class FishingModel(
    private val rows: List<FishRow>,
    private val store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
    farmSeason: Season,
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) {
    private val seasonChoice = MutableStateFlow<Season?>(farmSeason)
    private val lastFarmSeason = MutableStateFlow(farmSeason)

    /** The season shown; null is "All seasons". Starts at the farm's season; the user can change or clear it. */
    val seasonFilter: StateFlow<Season?> = seasonChoice.asStateFlow()

    /** The farm season [followFarmSeason] last saw: the Season section's default. */
    val farmSeason: StateFlow<Season> = lastFarmSeason.asStateFlow()

    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /**
     * The "Sort & filter" choices, saved under [LIST_ID]: Sort, Completed, then Season (session-only), Location,
     * Weather and Time of day. [ListDisplayOptionsMenu.layout] with [PILL_SECTIONS] puts Season and Completed in pill
     * rows and leaves the sheet Sort, Location, Weather, Time of day (iOS order).
     */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = displayOptions,
        extraSections = { menu -> filterSections(menu) },
    )

    /** The choices as they stand: the season and the saved filters. */
    val filters: FishFilterChoices get() = FishFilterChoices.of(menu.options.value, seasonChoice.value)

    /**
     * Moves the season choice to [season] only when the farm's season changed since the last call (iOS SVG-131): the
     * list calls this each time it appears, so re-applying it on every return would undo "All seasons".
     */
    fun followFarmSeason(season: Season) {
        if (season == lastFarmSeason.value) return
        lastFarmSeason.value = season
        seasonChoice.value = season
    }

    /** The Season section's choice; null is "All seasons". Never saved. */
    fun chooseSeason(season: Season?) {
        seasonChoice.value = season
    }

    /** What the season choice shows, in words ("Summer", "All seasons"). */
    val seasonTitle: String get() = seasonChoice.value?.let(::seasonTitle) ?: ALL_SEASONS_TITLE

    /** The viewed player's caught fish on farm [farmId], by `Fish.json` id, re-keyed on every switch of player. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun caught(farmId: Long): Flow<Set<String>> = player.viewedOn(farmId).flatMapLatest { playerId ->
        store.completedIds(farmId, TrackerDomains.FISH, playerId)
    }

    /** Every fish with its catch per [caught], in `Fish.json` order. */
    fun allFish(caught: Set<String>): List<Fish> = rows.map { Fish.of(it, it.id in caught) }

    /** What the list shows for [caught] and [search] under the current choices. iOS `fish`, then the search. */
    fun fish(caught: Set<String>, search: String = this.search.value): List<Fish> =
        shown(allFish(caught), menu.options.value, filters, search)

    /** What the list says when [fish] (before the search) is empty; null when no choice is why. iOS `emptyState`. */
    fun emptyState(caught: Set<String>): ListEmptyState? = emptyState(allFish(caught), menu.options.value, filters)

    /** The list on farm [farmId] after every catch, choice and keystroke. */
    fun state(farmId: Long): Flow<FishingListState> =
        combine(caught(farmId), menu.options, seasonChoice, search) { caught, options, season, text ->
            state(allFish(caught), options, FishFilterChoices.of(options, season), text)
        }.distinctUntilChanged()

    /**
     * The "Nothing matches these filters" way out once the search is empty: All seasons (not the farm's, which may be
     * the filter that matched nothing) and every saved filter to its default. Hide completed and the sort stay.
     */
    fun clearFilters() {
        seasonChoice.value = null
        menu.update {
            it.withExtra(TIME_OF_DAY_EXTRA, null).withExtra(LOCATION_EXTRA, null).withExtra(WEATHER_EXTRA, null)
        }
    }

    /**
     * Checks [fishId] (a `Fish.json` id) off or back on on farm [farmId], for the player viewed **now**
     * ([ChecklistPlayer.forWrite], looked up once per write; iOS `farmhandID()` at write time). A check-off.
     */
    suspend fun toggle(farmId: Long, fishId: String) {
        store.toggleCompleted(farmId, TrackerDomains.FISH, fishId, player.forWrite(farmId))
    }

    /** The detail of [fishId] (a `Fish.json` id or its item id) with its catch per [caught]; null for no such fish. */
    fun detail(fishId: String, caught: Set<String>): FishDetail? {
        val row = rows.firstOrNull { it.id == fishId } ?: rows.firstOrNull { it.itemId == fishId } ?: return null
        return detail(Fish.of(row, row.id in caught))
    }

    private fun filterSections(menu: ListDisplayOptionsMenu): List<ListDisplayOptionsMenu.Section> {
        val options = menu.options.value
        val chosen = FishFilterChoices.of(options, seasonChoice.value)
        val farm = lastFarmSeason.value
        val seasons = listOf<Season?>(null) + Season.entries
        return listOf(
            ListDisplayOptionsMenu.Section(
                key = SEASON_SECTION_KEY,
                title = SEASON_TITLE,
                choices = seasons.map { season ->
                    ListDisplayOptionsMenu.Choice(
                        title = season?.let(::seasonTitle) ?: ALL_SEASONS_TITLE,
                        pillTitle = if (season == null) ALL_PILL_TITLE else null,
                        isOn = season == chosen.season,
                        isDefault = season == farm,
                    ) { chooseSeason(season) }
                },
            ),
            ListDisplayOptionsMenu.Section(
                key = LOCATION_SECTION_KEY,
                title = LOCATION_TITLE,
                choices = FishLocationFilter.entries.map { location ->
                    ListDisplayOptionsMenu.Choice(
                        title = location.title,
                        pillTitle = location.pillTitle.takeIf { it != location.title },
                        isOn = location == chosen.location,
                        isDefault = location == FishLocationFilter.ALL,
                    ) { menu.update { it.withExtra(LOCATION_EXTRA, location.raw) } }
                },
            ),
            ListDisplayOptionsMenu.Section(
                key = WEATHER_SECTION_KEY,
                title = WEATHER_TITLE,
                choices = FishWeatherFilter.entries.map { weather ->
                    ListDisplayOptionsMenu.Choice(
                        title = weather.title,
                        isOn = weather == chosen.weather,
                        isDefault = weather == FishWeatherFilter.ANY,
                        icon = weather.icon,
                    ) { menu.update { it.withExtra(WEATHER_EXTRA, weather.raw) } }
                },
            ),
            ListDisplayOptionsMenu.Section(
                key = TIME_OF_DAY_SECTION_KEY,
                title = TIME_OF_DAY_TITLE,
                choices = FishTimeOfDay.entries.map { time ->
                    ListDisplayOptionsMenu.Choice(
                        title = time.title,
                        pillTitle = time.pillTitle,
                        isOn = time == chosen.timeOfDay,
                        isDefault = time == FishTimeOfDay.ANY,
                    ) { menu.update { it.withExtra(TIME_OF_DAY_EXTRA, time.raw) } }
                },
            ),
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it. iOS `listID`. */
        const val LIST_ID = "fishing"

        // The `extras` keys of the saved entry. Persisted: never change them. iOS `Extra`.
        const val TIME_OF_DAY_EXTRA = "timeOfDay"
        const val LOCATION_EXTRA = "location"
        const val WEATHER_EXTRA = "weather"

        // Section keys: the stable English names a pill row matches; never localized. iOS `SectionTitle`.
        const val SEASON_SECTION_KEY = "Season"
        const val TIME_OF_DAY_SECTION_KEY = "Time of day"
        const val LOCATION_SECTION_KEY = "Location"
        const val WEATHER_SECTION_KEY = "Weather"

        /** The header's pill rows: Season, then "Missing | All" (iOS `pillSections`). */
        val PILL_SECTIONS: List<String> = listOf(SEASON_SECTION_KEY, ListDisplayOptionsMenu.COMPLETED_SECTION_KEY)

        // Words drawn. English until the languages ticket (S9, D9).
        val PLACEHOLDER: String get() = tr("Search fish")
        val SEASON_TITLE: String get() = tr("Season")
        val TIME_OF_DAY_TITLE: String get() = tr("Time of day")
        val LOCATION_TITLE: String get() = tr("Location")
        val WEATHER_TITLE: String get() = tr("Weather")
        val ALL_SEASONS_TITLE: String get() = tr("All seasons")
        val ALL_PILL_TITLE: String get() = trc("FishingFeature", "All")
        val LOCATIONS_TITLE: String get() = tr("Locations")
        val DESCRIPTION_TITLE: String get() = tr("Description")
        const val NO_LOCATION = "—"
        val FISHING_LEVEL_TITLE: String get() = tr("Fishing Level")
        val BEHAVIOR_TITLE: String get() = tr("Behavior")
        val DIFFICULTY_TITLE: String get() = tr("Difficulty")
        val XP_TITLE: String get() = tr("XP")

        /** "Spring": iOS `rawValue.capitalized`, through the one season title ([Season.displayName]). */
        fun seasonTitle(season: Season): String = season.displayName

        /** The model on [guideData]'s `Fish.json`, starting at [farmSeason]. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            displayOptions: ListDisplayOptionsStore,
            farmSeason: Season,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): FishingModel = FishingModel(guideData.fish().rows, store, displayOptions, farmSeason, player)

        /** The list for [all] under [options], [filters] and [searchText]: iOS `reloadRows`. */
        fun state(all: List<Fish>, options: ListDisplayOptions, filters: FishFilterChoices, searchText: String): FishingListState {
            val beforeSearch = shown(all, options, filters, "")
            val query = StardewListSearch(searchText)
            val fish = beforeSearch.filter { query.matches(it.name) }
            val emptyState = when {
                beforeSearch.isEmpty() -> emptyState(all, options, filters)
                fish.isEmpty() -> ListEmptyState.NoMatches
                else -> null
            }
            return FishingListState(all, fish, emptyState, options, filters, searchText)
        }

        /** The choices, Hide completed, the sort, then the search by name. */
        fun shown(all: List<Fish>, options: ListDisplayOptions, filters: FishFilterChoices, searchText: String): List<Fish> {
            val query = StardewListSearch(searchText)
            val kept = all.filter { filters.matches(it) && (options.showCompleted || !it.isCompleted) && query.matches(it.name) }
            return when (options.sort) {
                ListSort.IN_GAME -> kept.sortedInGameOrder(id = { it.itemId }, name = { it.name })
                ListSort.ALPHABETICAL -> kept.sortedBy { it.name }
            }
        }

        /** iOS `emptyState`: over the choices alone, before the search. */
        fun emptyState(all: List<Fish>, options: ListDisplayOptions, filters: FishFilterChoices): ListEmptyState? {
            val byChoice = all.filter(filters::matches)
            return ListEmptyState.resolve(
                hidingCompleted = !options.showCompleted,
                matchesWithCompleted = byChoice.isNotEmpty(),
                filtersActive = filters.isActive,
            )
        }

        /** The detail's content for [fish]: iOS `FishDetailViewController`'s `timeText`, `weathers`, `statRows`, ... */
        fun detail(fish: Fish): FishDetail {
            val pictures = if (fish.isLegendary) {
                val asset = fish.name.replace(' ', '_')
                listOf(
                    FishPicture("Map_$asset", tr("Map showing where to catch %@", fish.name)),
                    FishPicture("${asset}_Location", tr("Where to stand to catch %@", fish.name)),
                )
            } else {
                emptyList()
            }
            val spoken = fish.times.joinToString(", ") { trc("FishingFeature", "%@ to %@", hourText(it.start), hourText(it.end)) }
            return FishDetail(
                fish = fish,
                line = fish.seasonsDisplay,
                timeLines = fish.times.map { "${hourText(it.start)} - ${hourText(it.end)}" },
                timeAccessibilityLabel = trc("FishingFeature", "Time: %@", spoken),
                weathers = buildList {
                    if (fish.bitesInSun) add(FishWeatherFilter.SUNNY.title to FishWeatherFilter.SUNNY.icon!!)
                    if (fish.bitesInRain) add(FishWeatherFilter.RAINY.title to FishWeatherFilter.RAINY.icon!!)
                },
                statRows = statRows(fish.stats),
                locations = fish.locations.ifEmpty { listOf(NO_LOCATION) },
                pictures = pictures,
                facts = listOf(
                    FISHING_LEVEL_TITLE to fish.fishingLevel.toString(),
                    BEHAVIOR_TITLE to fish.behavior,
                    DIFFICULTY_TITLE to fish.difficulty.toString(),
                    XP_TITLE to fish.xp.toString(),
                ),
                description = fish.description.takeIf { it.isNotBlank() },
            )
        }

        /** iOS `GDStats`: a quality is kept only when its price, energy and health all exist. */
        fun statRows(stats: QualityStats): List<FishStatRow> =
            listOf(
                FishStatRow.Quality.NORMAL to stats.base,
                FishStatRow.Quality.SILVER to stats.silver,
                FishStatRow.Quality.GOLD to stats.gold,
                FishStatRow.Quality.IRIDIUM to stats.iridium,
            ).mapNotNull { (quality, row: StatRow?) ->
                val price = row?.price ?: return@mapNotNull null
                val energy = row.energy ?: return@mapNotNull null
                val health = row.health ?: return@mapNotNull null
                FishStatRow(quality, price, energy, health)
            }

        /**
         * A whole game hour on the 6–26 scale as legacy printed it: 6 → "6:00 AM", 13 → "1:00 PM", 24 → "12:00 AM",
         * 26 → "2:00 AM". iOS `StardewTimeFormatter.displayString(forHour:)`; never the device's locale.
         */
        fun hourText(hour: Int): String {
            val h = hour % 24
            val h12 = if (h % 12 == 0) 12 else h % 12
            return "$h12:00 ${if (h < 12) "AM" else "PM"}"
        }
    }
}
