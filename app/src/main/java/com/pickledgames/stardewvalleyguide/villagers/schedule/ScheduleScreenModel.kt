package com.pickledgames.stardewvalleyguide.villagers.schedule

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleVariant
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the schedule shows: a season, a weekday, dry or rain, the world facts toggled on, and whether every variant is
 * listed. iOS `ScheduleFilters` (`ScheduleViewModel.swift` at `034ccf35`). Session state (gate G4): never written to
 * the farm or the list options, and it starts from the farm each time the screen opens; the screen keeps it in its saved
 * state while it is on the stack (ASV-344), farm date included.
 *
 * iOS SVG-318 D5: the farm's day of the month counts only while the chosen season and weekday are the farm's own, so a
 * date variant ("Spring 4") shows on its day and a chosen other day shows that weekday's plan.
 */
data class ScheduleFilters(
    val season: Season,
    val weekday: FarmWeekday,
    val rain: Boolean = false,
    val flags: Set<ScheduleFlag> = emptySet(),
    val showAll: Boolean = false,
    /** The farm's own date when the screen opened (kept across a tab switch or a rotation, as iOS keeps it). */
    val farmSeason: Season,
    val farmDay: Int,
    val farmWeekday: FarmWeekday,
    val farmYear: Int,
) {
    /** The day the resolver reads. */
    val context: ScheduleContext
        get() {
            val onFarmDate = season == farmSeason && weekday == farmWeekday
            return ScheduleContext(
                season = season, dayOfMonth = if (onFarmDate) farmDay else null, weekday = weekday, rain = rain,
                flags = flags, year = farmYear,
            )
        }

    companion object {
        /**
         * The farm's season and weekday, dry, no fact toggled on, the one variant that applies. The weekday is
         * ASV-161's [FarmDate.weekday]; [FarmDate.of] clamps the day to 1…28 first, so [FarmWeekday.ofDay] never sees 0.
         */
        fun default(farm: FarmContext): ScheduleFilters {
            val date = FarmDate.of(farm)
            return ScheduleFilters(
                season = date.season, weekday = date.weekday, farmSeason = date.season, farmDay = date.day,
                farmWeekday = date.weekday, farmYear = date.year,
            )
        }
    }
}

/** One variant as drawn: its label over its timed places, "9:00 AM — Pierre's General Store". iOS `ScheduleCard`. */
data class ScheduleCard(
    val id: String,
    val title: String,
    val lines: List<String>,
    /** A member of the card above's alternative group: "or (game picks)" sits between them. */
    val isAlternativeOfPrevious: Boolean,
) {
    /** One screen-reader stop: the label then each line. */
    val accessibilityLabel: String get() = (listOf(title) + lines).joinToString(", ")
}

/** One snapshot of the schedule screen: what [ScheduleScreenModel.state] emits. */
data class ScheduleScreenState(
    val filters: ScheduleFilters,
    val search: String,
    val cards: List<ScheduleCard>,
    val emptyState: ListEmptyState?,
)

/**
 * A villager's text schedule screen's logic: a port of iOS `ScheduleViewModel` at `034ccf35`
 * (`Packages/ScheduleFeature/Sources/ScheduleFeature/ScheduleViewModel.swift`) as a plain class. The screen
 * (ASV-174) collects [state] and draws [menu]'s sections; nothing here is Compose or Android UI.
 *
 * - The filters are session state (G4): [menu] is ASV-165's [ListDisplayOptionsMenu.sessionOnly], with no sort or
 *   completed section; every section is this model's, and each choice sets this model's state, then calls
 *   [ListDisplayOptionsMenu.refresh] so an open sheet redraws (ASV-331, ASV-344). Nothing is written.
 * - Season and Weekday are the pill rows; Weather, Variants and one "No / Yes" section per world fact present in this
 *   villager's variants are in the sheet.
 * - One card per variant; an alternative group shows its first member, then "or (game picks)", then the others.
 *
 * [spouseId] is the farm's spouse (`FriendshipProgress.spouseId`): when it is this villager and a variant names
 * `married`, the filters start with "Married to <name>" on (iOS SVG-319 gate G8).
 */
class ScheduleScreenModel(
    val villagerId: String,
    val villagerName: String,
    val resolver: ScheduleResolver,
    farm: FarmContext,
    spouseId: String? = null,
) {
    private val _state: MutableStateFlow<ScheduleScreenState>

    /** The filters, search, cards and empty state as they stand now. */
    val state: StateFlow<ScheduleScreenState>

    /** The choice model the list header's pills and the filter sheet draw. Session only: it writes nothing. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.sessionOnly(
        showsSortSection = false,
        showsCompletedSection = false,
        extraSections = { sections },
    )

    init {
        var filters = ScheduleFilters.default(farm)
        val namesMarried = resolver.variants(villagerId).any { ScheduleFlag.MARRIED in flagsOf(it) }
        if (spouseId != null && spouseId == villagerId && namesMarried) filters = filters.copy(flags = setOf(ScheduleFlag.MARRIED))
        _state = MutableStateFlow(build(filters, ""))
        state = _state.asStateFlow()
    }

    val filters: ScheduleFilters get() = _state.value.filters
    val search: String get() = _state.value.search
    val cards: List<ScheduleCard> get() = _state.value.cards
    val emptyState: ListEmptyState? get() = _state.value.emptyState

    /** The world facts this villager's variants name, in the enum's order: the sheet's "No / Yes" sections. */
    val flagsPresent: List<ScheduleFlag>
        get() {
            val named = resolver.variants(villagerId).flatMapTo(HashSet(), ::flagsOf)
            return ScheduleFlag.entries.filter { it in named }
        }

    /** The flag's stable English name: its filter section's key, never localized (iOS SVG-539). */
    fun key(flag: ScheduleFlag): String = when (flag) {
        ScheduleFlag.COMMUNITY_CENTER_RESTORED -> L("Community Center restored")
        ScheduleFlag.BUS_RESTORED -> L("Bus repaired")
        ScheduleFlag.BEACH_BRIDGE_REPAIRED -> L("Beach bridge repaired")
        ScheduleFlag.RAILROAD_OPEN -> L("Railroad open")
        ScheduleFlag.GREEN_RAIN -> L("Green Rain")
        ScheduleFlag.MARRIED -> "Married to $villagerName"
    }

    /** The flag's drawn words. */
    fun title(flag: ScheduleFlag): String =
        if (flag == ScheduleFlag.MARRIED) tr("Married to %@", villagerName) else tr(key(flag))

    // Filters (session state)

    fun setSeason(season: Season) = change { it.copy(season = season) }
    fun setWeekday(weekday: FarmWeekday) = change { it.copy(weekday = weekday) }
    fun setRain(rain: Boolean) = change { it.copy(rain = rain) }
    fun setShowAll(showAll: Boolean) = change { it.copy(showAll = showAll) }
    fun setFlag(flag: ScheduleFlag, isOn: Boolean) = change { it.copy(flags = if (isOn) it.flags + flag else it.flags - flag) }

    /**
     * Puts back the filters and search the screen kept across a tab switch or a rotation (ASV-344, A13), the farm date
     * taken at the first open included, so the screen is the one left: one rebuild, then the sheet's signal.
     */
    fun restore(filters: ScheduleFilters, search: String) {
        _state.value = build(filters, search)
        menu.refresh()
    }

    /** The search field's text: only the places in the list are searched. */
    fun setSearch(text: String) {
        if (text == _state.value.search) return
        _state.value = build(_state.value.filters, text)
    }

    /** The empty state's way out: the search is what narrowed the list, so it is cleared. */
    @Suppress("UNUSED_PARAMETER")
    fun resolve(state: ListEmptyState) = setSearch("")

    /** A filter choice: the new cards, then [ListDisplayOptionsMenu.refresh], as the sections read [filters]. */
    private fun change(edit: (ScheduleFilters) -> ScheduleFilters) {
        _state.value = build(edit(_state.value.filters), _state.value.search)
        menu.refresh()
    }

    // Cards

    private fun build(filters: ScheduleFilters, search: String): ScheduleScreenState {
        val shown = if (filters.showAll) resolver.variants(villagerId) else resolver.alternatives(villagerId, filters.context)
        val query = StardewListSearch(search)
        val made = mutableListOf<ScheduleCard>()
        // The alternative group (name and shared priority) of the card last drawn.
        var lastGroup: String? = null
        for (variant in shown) {
            val lines = variant.entries
                .filter { query.matches(it.locationName) }
                .map { "${ScheduleTime.display(it.time)} — ${it.locationName}" }
            if (lines.isEmpty()) continue
            val group = variant.condition.alternativeGroup?.let { "$it#${variant.priority}" }
            val joins = group != null && group == lastGroup
            made += ScheduleCard(id = variant.id, title = variant.label, lines = lines, isAlternativeOfPrevious = joins)
            lastGroup = group
        }
        val empty = if (made.isEmpty() && query.isActive) ListEmptyState.NoMatches else null
        return ScheduleScreenState(filters = filters, search = search, cards = made, emptyState = empty)
    }

    // Sections (the choice model the header and the sheet draw)

    /** Season, Weekday, Weather, Variants, then one section per [flagsPresent]. */
    val sections: List<ListDisplayOptionsMenu.Section>
        get() = listOf(seasonSection(), weekdaySection(), weatherSection(), variantsSection()) + flagsPresent.map(::flagSection)

    private fun seasonSection(): ListDisplayOptionsMenu.Section {
        val filters = filters
        return ListDisplayOptionsMenu.Section(
            key = SEASON_SECTION_KEY, title = tr(SEASON_SECTION_KEY),
            choices = Season.entries.map { season ->
                ListDisplayOptionsMenu.Choice(
                    title = title(season), isOn = filters.season == season, isDefault = season == filters.farmSeason,
                ) { setSeason(season) }
            },
        )
    }

    private fun weekdaySection(): ListDisplayOptionsMenu.Section {
        val filters = filters
        return ListDisplayOptionsMenu.Section(
            key = WEEKDAY_SECTION_KEY, title = tr(WEEKDAY_SECTION_KEY),
            choices = FarmWeekday.entries.map { weekday ->
                ListDisplayOptionsMenu.Choice(
                    title = title(weekday), pillTitle = shortTitle(weekday), isOn = filters.weekday == weekday,
                    isDefault = weekday == filters.farmWeekday,
                ) { setWeekday(weekday) }
            },
        )
    }

    private fun weatherSection(): ListDisplayOptionsMenu.Section {
        val rain = filters.rain
        return ListDisplayOptionsMenu.Section(
            key = WEATHER_SECTION_KEY, title = tr(WEATHER_SECTION_KEY),
            choices = listOf(
                ListDisplayOptionsMenu.Choice(DRY_TITLE, isOn = !rain, isDefault = true) { setRain(false) },
                ListDisplayOptionsMenu.Choice(RAIN_TITLE, isOn = rain) { setRain(true) },
            ),
        )
    }

    private fun variantsSection(): ListDisplayOptionsMenu.Section {
        val showAll = filters.showAll
        return ListDisplayOptionsMenu.Section(
            key = VARIANTS_SECTION_KEY, title = tr(VARIANTS_SECTION_KEY),
            choices = listOf(
                ListDisplayOptionsMenu.Choice(APPLIES_TITLE, isOn = !showAll, isDefault = true) { setShowAll(false) },
                ListDisplayOptionsMenu.Choice(SHOW_ALL_TITLE, isOn = showAll) { setShowAll(true) },
            ),
        )
    }

    private fun flagSection(flag: ScheduleFlag): ListDisplayOptionsMenu.Section {
        val isOn = flag in filters.flags
        return ListDisplayOptionsMenu.Section(
            key = key(flag), title = title(flag),
            choices = listOf(
                ListDisplayOptionsMenu.Choice(NO_TITLE, isOn = !isOn, isDefault = true) { setFlag(flag, false) },
                ListDisplayOptionsMenu.Choice(YES_TITLE, isOn = isOn) { setFlag(flag, true) },
            ),
        )
    }

    companion object {
        // Section keys: the stable English names a pill row matches, never localized (iOS SVG-539, R51). Each is
        // also the catalog key of the section's drawn title.
        val SEASON_SECTION_KEY: String = L("Season")
        val WEEKDAY_SECTION_KEY: String = L("Weekday")
        val WEATHER_SECTION_KEY: String = L("Weather")
        val VARIANTS_SECTION_KEY: String = L("Variants")

        /** The list header's pill rows, top to bottom (iOS D7): pass to [ListDisplayOptionsMenu.layout]. */
        val PILL_SECTION_KEYS = listOf(SEASON_SECTION_KEY, WEEKDAY_SECTION_KEY)

        val PLACEHOLDER: String get() = tr("Search places")
        val DRY_TITLE: String get() = tr("Dry")
        val RAIN_TITLE: String get() = tr("Rain")
        val APPLIES_TITLE: String get() = tr("The one that applies")
        val SHOW_ALL_TITLE: String get() = tr("Show all variants")
        val NO_TITLE: String get() = tr("No")
        val YES_TITLE: String get() = tr("Yes")
        val ALTERNATIVE_TEXT: String get() = tr("or (game picks)")
        val NO_SCHEDULE_TEXT: String get() = tr("No schedule")

        /** Display words for the season: no raw value reaches the screen. */
        fun title(season: Season): String = when (season) {
            Season.SPRING -> tr("Spring")
            Season.SUMMER -> tr("Summer")
            Season.FALL -> tr("Fall")
            Season.WINTER -> tr("Winter")
        }

        fun title(weekday: FarmWeekday): String = when (weekday) {
            FarmWeekday.MONDAY -> tr("Monday")
            FarmWeekday.TUESDAY -> tr("Tuesday")
            FarmWeekday.WEDNESDAY -> tr("Wednesday")
            FarmWeekday.THURSDAY -> tr("Thursday")
            FarmWeekday.FRIDAY -> tr("Friday")
            FarmWeekday.SATURDAY -> tr("Saturday")
            FarmWeekday.SUNDAY -> tr("Sunday")
        }

        /** The pill's word: the first three letters ("Wed"), as iOS `ScheduleText.shortTitle`. */
        fun shortTitle(weekday: FarmWeekday): String = title(weekday).take(3)

        private fun flagsOf(variant: ScheduleVariant): List<ScheduleFlag> =
            (variant.condition.flags + variant.condition.notFlags).mapNotNull(ScheduleFlag::fromRaw)
    }
}
