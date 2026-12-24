package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * One villager on the friendship tracker, as drawn: every fact the row says, worked out once from the farm's store and
 * today. A port of iOS `FriendshipRow` (`Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipRows.swift` at
 * `034ccf35`). Pure values, so a test reads the words.
 */
data class FriendshipRow(
        /** The Villagers id, the key every friendship domain stores under. */
        val id: String,
        val name: String,
        /** The in-game order: the calendar of birthdays, as the Villagers list ([sortedByCalendar]). */
        val inGameOrder: Int,
        /** Stored hearts, clamped to [cap]; null when nothing is stored ("not set", which is not 0). */
        val hearts: Int?,
        /** 14 for the farm's spouse or roommate, else 10: the meter's length. */
        val cap: Int,
        /** Hearts at which the meter is full ([FriendshipRules.meterFull]): what hide-completed hides. */
        val meterFull: Int,
        val isPartner: Boolean,
        val giftsThisWeek: Int,
        val giftedToday: Boolean,
        /** One gift a day, two a week except a birthday or the partner, and never while the villager is away. */
        val canGiftToday: Boolean,
        val talkedToday: Boolean,
        /** [FriendshipRules.isAvailable]: false for Kent in Year 1 and Leo before Ginger Island. */
        val isAvailable: Boolean,
        val isBirthday: Boolean,
        /** "Loses points tonight" (never for a villager who is away). */
        val decays: Boolean
) {
    /** Whether the meter is full: hide-completed hides the row. */
    val isComplete: Boolean get() = (hearts ?: 0) >= meterFull

    /** Something can still be done today: talk, or give a gift. Never for a villager who is away. */
    val needsAttention: Boolean get() = isAvailable && (!talkedToday || canGiftToday)

    /** The talked-to box: checked or not, or null (no box) for a villager who is away. iOS `content.isChecked`. */
    val isChecked: Boolean? get() = if (isAvailable) talkedToday else null
}

/** One tag on a row: the words drawn, the words read aloud, and the art beside them. iOS `StardewRowStat`. */
data class FriendshipTag(val text: String, val spoken: String = text, val icon: Icon? = null) {
    /** iOS `FriendshipArt`: the screen maps each to its sprite. */
    enum class Icon { HEART, GIFT, BIRTHDAY }
}

/** The tracker's words, in one place: iOS `FriendshipText`. Nothing here is persisted. */
object FriendshipText {
    /** Kent's class: away until Spring 1, Year 2. */
    val AWAY_UNTIL_YEAR_TWO: String get() = tr("Away until Year 2")

    /** Leo's class: only once Ginger Island is unlocked. */
    val NEEDS_GINGER_ISLAND: String get() = tr("Needs Ginger Island")
    val GIFTED_TODAY: String get() = tr("Gifted today")
    val LOSES_POINTS_TONIGHT: String get() = tr("Loses points tonight")
    val NOT_SET: String get() = tr("Not set")
    val BIRTHDAY: String get() = tr("Birthday")
    val HEARTS_NOT_SET: String get() = tr("Hearts not set")

    /** Why a villager is away: Kent's or Leo's words; null for anyone available. */
    fun away(row: FriendshipRow): String? =
            if (row.isAvailable) null else if (row.id == "Leo") NEEDS_GINGER_ISLAND else AWAY_UNTIL_YEAR_TWO

    /** The meter's figure: "6/10", or "Not set". */
    fun heartsFigure(row: FriendshipRow): String = row.hearts?.let { "$it/${row.cap}" } ?: NOT_SET

    /** What a screen reader says for the meter: "6 of 10 hearts", "Hearts not set". */
    fun heartsSpoken(row: FriendshipRow): String = row.hearts?.let { tr("%@ of %@ hearts", it, row.cap) } ?: HEARTS_NOT_SET

    /** "1/2"; the partner has no weekly counter. */
    fun giftsFigure(row: FriendshipRow): String = "${row.giftsThisWeek}/${FriendshipRules.GIFTS_PER_WEEK}"

    /** "1 of 2 gifts this week". */
    fun giftsSpoken(row: FriendshipRow): String =
            tr("%@ of %@ gifts this week", row.giftsThisWeek, FriendshipRules.GIFTS_PER_WEEK)

    /**
     * The birthday badge: "×8" for anyone but the partner. For the spouse or roommate the badge says "Birthday" alone:
     * the game halves a spouse's gift friendship, so the app makes no ×8 claim for them (iOS decision, SVG-403).
     */
    fun birthdayFigure(row: FriendshipRow): String =
            if (row.isPartner) BIRTHDAY else "×${FriendshipRules.BIRTHDAY_GIFT_MULTIPLIER}"

    fun birthdaySpoken(row: FriendshipRow): String =
            if (row.isPartner) BIRTHDAY else tr("Birthday, gifts count ×%@", FriendshipRules.BIRTHDAY_GIFT_MULTIPLIER)

    /**
     * The row's tags, in order: the meter, the week's gifts (not for the partner), gifted today, the birthday badge
     * and the decay warning; for a villager who is away, why, and nothing else. iOS `FriendshipRowView.tags`.
     */
    fun tags(row: FriendshipRow): List<FriendshipTag> {
        away(row)?.let { return listOf(FriendshipTag(it)) }
        return buildList {
            add(FriendshipTag(heartsFigure(row), heartsSpoken(row), FriendshipTag.Icon.HEART))
            if (!row.isPartner) add(FriendshipTag(giftsFigure(row), giftsSpoken(row), FriendshipTag.Icon.GIFT))
            if (row.giftedToday) add(FriendshipTag(GIFTED_TODAY))
            if (row.isBirthday) add(FriendshipTag(birthdayFigure(row), birthdaySpoken(row), FriendshipTag.Icon.BIRTHDAY))
            if (row.decays) add(FriendshipTag(LOSES_POINTS_TONIGHT))
        }
    }
}

/**
 * Every friendship domain of one farm as one player sees it, read in one store query ([FarmStore.progressByDomain], so
 * one Room observer for the whole list, never one per villager or per domain; ASV-411, BACKLOG 10.2.8). Every
 * [FriendshipRow] is derived from it by the same rules [FriendshipProgress] applies to one villager.
 */
data class FriendshipSnapshot(
        val spouseId: String? = null,
        /** Raw stored hearts by villager id (not clamped; [FriendshipListModel.row] clamps to the cap). */
        val hearts: Map<String, Int> = emptyMap(),
        val dating: Set<String> = emptySet(),
        val talked: Set<String> = emptySet(),
        val giftStamps: Map<String, List<Int>> = emptyMap()
) {
    /** [villagerId]'s stored hearts clamped to the cap ([FriendshipProgress.storedHearts]); null when nothing is stored. */
    fun storedHearts(villagerId: String): Int? = hearts[villagerId]?.coerceIn(0, cap(villagerId))

    /** 14 for the spouse or roommate, else 10 ([FriendshipProgress.cap]). */
    fun cap(villagerId: String): Int =
            if (spouseId == villagerId) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS

    companion object {
        /** The domains [observe] reads in its one query. */
        val DOMAINS: List<String> = listOf(
                TrackerDomains.SPOUSE, TrackerDomains.FRIENDSHIP_HEARTS, TrackerDomains.FRIENDSHIP_DATING,
                TrackerDomains.FRIENDSHIP_TALKED, TrackerDomains.FRIENDSHIP_GIFTS
        )

        /** Farm [farmId]'s friendship domains as [playerId] sees them, re-emitted on every write to any of them. */
        fun observe(store: FarmStore, farmId: Long, playerId: String = ProgressScope.HOST): Flow<FriendshipSnapshot> =
                store.progressByDomain(farmId, DOMAINS, playerId).map { slots ->
                    val hearts = slots[TrackerDomains.FRIENDSHIP_HEARTS].orEmpty()
                    val dating = slots[TrackerDomains.FRIENDSHIP_DATING].orEmpty()
                    val talked = slots[TrackerDomains.FRIENDSHIP_TALKED].orEmpty()
                    val gifts = slots[TrackerDomains.FRIENDSHIP_GIFTS].orEmpty()
                    FriendshipSnapshot(
                            spouseId = slots[TrackerDomains.SPOUSE]?.get(FriendshipProgress.SPOUSE_ENTRY_ID)?.textValue,
                            hearts = hearts.mapNotNull { (id, s) -> s.intValue?.let { id to it } }.toMap(),
                            dating = dating.filterValues { it.textValue == FriendshipProgress.DATING_ON_VALUE }.keys,
                            talked = talked.filterValues { it.completed }.keys,
                            giftStamps = gifts.mapValues { (_, s) -> FriendshipRules.stamps(s.textValue) }
                                    .filterValues { it.isNotEmpty() }
                    )
                }.distinctUntilChanged()
    }
}

/** One snapshot of the tracker list: iOS `FriendshipViewModel` after `reload()`. */
data class FriendshipListState(
        /** Every villager, in the list's sort, before search and filters. */
        val allRows: List<FriendshipRow>,
        /** What the list shows now. */
        val rows: List<FriendshipRow>,
        val emptyState: ListEmptyState?,
        val options: ListDisplayOptions,
        val search: String
) {
    val relevantNow: Boolean get() = TrackerListState.relevantNow(options)
    val needsAttention: Boolean get() = options.extras[FriendshipListModel.NEEDS_ATTENTION_EXTRA] == FriendshipListModel.NEEDS_ATTENTION_ON
    val shownNames: List<String> get() = rows.map { it.name }

    fun row(id: String): FriendshipRow? = allRows.firstOrNull { it.id == id }
}

/**
 * The friendship tracker's logic: a port of iOS `FriendshipViewModel` at `034ccf35`
 * (`Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipViewModel.swift`) as a plain class fed by [Flow]s.
 * The screen (ASV-176) collects [state], sets [search], draws [menu] and wires [openVillager].
 *
 * - A row per villager on today's absolute day ([FarmDate.absoluteDay] of [context]).
 * - Sort: in-game (the birthday calendar, as the Villagers list) or A–Z.
 * - Hide-completed hides villagers whose meter is full ([FriendshipRules.meterFull]).
 * - "Relevant now" (extras [TrackerListState.RELEVANT_NOW_EXTRA]: absent = on, `"off"` = off) hides villagers who are
 *   away.
 * - "Needs attention" (extras [NEEDS_ATTENTION_EXTRA], [NEEDS_ATTENTION_ON] when on) keeps only villagers the farmer
 *   can still talk to or give a gift today.
 *
 * Only the box writes a check-off ([toggleTalked] through [flipTalked]); search, sort and filters write display choices.
 */
class FriendshipListModel(
        villagers: Flow<List<VillagerRow>>,
        marriages: Flow<List<MarriageRow>>,
        context: Flow<FarmContext>,
        friendship: Flow<FriendshipSnapshot>,
        displayOptions: ListDisplayOptionsStore,
        /**
         * Flips a villager's talked-to box, deciding from the stored box inside the write (the player it lands on is
         * looked up then: [FriendshipProgress.toggleTalked]), never from the row as drawn.
         */
        private val flipTalked: suspend (villagerId: String) -> Unit
) {
    /** The search field's text ("Search villagers"). */
    val search = MutableStateFlow("")

    /** The list's "Sort & filter" choices, saved under [LIST_ID]: Sort, Completed, Relevant now, Needs attention. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
            listId = LIST_ID,
            store = displayOptions,
            extraSections = { menu -> listOf(TrackerListState.relevantNowSection(menu), attentionSection(menu)) }
    )

    /** Where the host pushes a villager's editor; null opens nothing. */
    var openVillager: ((String) -> Unit)? = null

    /** Every villager's row, in the birthday calendar's order, before the sort, search and filters. */
    private val calendarRows: Flow<List<FriendshipRow>> =
            combine(villagers, marriages, context, friendship) { rows, marriageRows, farm, snapshot ->
                val today = FarmDate.of(farm).absoluteDay
                val marriageById = marriageRows.associateBy { it.villagerId }
                rows.sortedByCalendar { StardewDate.of(it.birthday) }.mapIndexed { order, villager ->
                    row(villager, order, marriageById[villager.id], snapshot, today, farm.gingerIslandUnlocked)
                }
            }

    val state: Flow<FriendshipListState> =
            combine(calendarRows, menu.options, search) { calendar, options, text -> state(calendar, options, text) }
                    .distinctUntilChanged()

    /**
     * The talked-to box: the list's one check-off, flipped from the box as stored when the write runs ([flipTalked]).
     * A villager who is away has no box, so nothing is written and this returns false.
     */
    suspend fun toggleTalked(villagerId: String): Boolean {
        val row = state.first().row(villagerId) ?: return false
        if (!row.isAvailable) return false
        flipTalked(villagerId)
        return true
    }

    fun open(villagerId: String) {
        openVillager?.invoke(villagerId)
    }

    /**
     * The empty state's way out: show full meters; or clear the search, and if that is not what hid the rows, turn the
     * filters off. Display choices only.
     */
    fun resolve(emptyState: ListEmptyState) {
        when (emptyState) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches ->
                if (StardewListSearch(search.value).isActive) {
                    search.value = ""
                } else {
                    menu.update {
                        it.withExtra(NEEDS_ATTENTION_EXTRA, null)
                                .withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF)
                    }
                }
        }
    }

    private fun attentionSection(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Section {
        val on = menu.options.value.extras[NEEDS_ATTENTION_EXTRA] == NEEDS_ATTENTION_ON
        return ListDisplayOptionsMenu.Section(
                key = ATTENTION_SECTION_KEY,
                title = ATTENTION_TITLE,
                choices = listOf(
                        ListDisplayOptionsMenu.Choice(ATTENTION_ALL_TITLE, isOn = !on, isDefault = true) {
                            menu.update { it.withExtra(NEEDS_ATTENTION_EXTRA, null) }
                        },
                        ListDisplayOptionsMenu.Choice(ATTENTION_TITLE, isOn = on) {
                            menu.update { it.withExtra(NEEDS_ATTENTION_EXTRA, NEEDS_ATTENTION_ON) }
                        }
                )
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it. */
        const val LIST_ID = "friendship"
        val PLACEHOLDER: String get() = tr("Search villagers")

        /** The extras key for "Needs attention". Persisted: never change it. */
        const val NEEDS_ATTENTION_EXTRA = "needsAttention"

        /** Its value when on; absent is off. Persisted: never change it. */
        const val NEEDS_ATTENTION_ON = "on"

        /** The Needs attention section's stable key: never localized. */
        val ATTENTION_SECTION_KEY: String = L("Needs attention")
        val ATTENTION_TITLE: String get() = tr("Needs attention")
        val ATTENTION_ALL_TITLE: String get() = tr("All villagers")

        /**
         * [villager]'s row on absolute day [today]: the same rules as [FriendshipProgress]'s per-villager reads (cap,
         * clamp, meter full, gifts, decay), applied to one [snapshot] of the farm.
         */
        fun row(
                villager: VillagerRow,
                order: Int,
                marriage: MarriageRow?,
                snapshot: FriendshipSnapshot,
                today: Int,
                gingerIslandUnlocked: Boolean
        ): FriendshipRow {
            val id = villager.id
            val partner = snapshot.spouseId == id
            val cap = if (partner) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS
            val hearts = snapshot.hearts[id]?.coerceIn(0, cap)
            val talked = id in snapshot.talked
            val stamps = snapshot.giftStamps[id].orEmpty()
            val status = FriendshipRules.status(partner, marriage?.kind, id in snapshot.dating)
            val meterFull = FriendshipRules.meterFull(villager.marriageable, status)
            val available = FriendshipRules.isAvailable(id, today, gingerIslandUnlocked)
            val birthday = FriendshipRules.isBirthday(villager.birthday, today)
            return FriendshipRow(
                    id = id, name = villager.name, inGameOrder = order, hearts = hearts, cap = cap,
                    meterFull = meterFull, isPartner = partner,
                    giftsThisWeek = FriendshipRules.giftsThisWeek(stamps, today),
                    giftedToday = FriendshipRules.giftedToday(stamps, today),
                    canGiftToday = available && FriendshipRules.canGiftToday(stamps, today, birthday, partner),
                    talkedToday = talked, isAvailable = available, isBirthday = birthday,
                    decays = available && FriendshipRules.decayWarning(hearts, talked, status, meterFull)
            )
        }

        /** The list as [options] and [searchText] leave it: iOS `FriendshipViewModel.reload`. */
        fun state(calendar: List<FriendshipRow>, options: ListDisplayOptions, searchText: String): FriendshipListState {
            val built = when (options.sort) {
                ListSort.IN_GAME -> calendar
                ListSort.ALPHABETICAL -> calendar.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            }
            val query = StardewListSearch(searchText)
            val relevantNow = TrackerListState.relevantNow(options)
            val needsAttention = options.extras[NEEDS_ATTENTION_EXTRA] == NEEDS_ATTENTION_ON
            fun shown(showCompleted: Boolean) = built.filter { row ->
                query.matches(row.name) &&
                        (showCompleted || !row.isComplete) &&
                        (!relevantNow || row.isAvailable) &&
                        (!needsAttention || row.needsAttention)
            }
            val rows = shown(options.showCompleted)
            val emptyState = if (rows.isEmpty() && built.isNotEmpty()) {
                ListEmptyState.resolve(
                        hidingCompleted = !options.showCompleted,
                        matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                        filtersActive = query.isActive || needsAttention || (relevantNow && built.any { !it.isAvailable })
                )
            } else {
                null
            }
            return FriendshipListState(built, rows, emptyState, options, searchText)
        }

        /**
         * The model for farm [farmId] as [playerId] sees it: villagers from [guideData], marriages from [VillagerTables],
         * the farm's date and Ginger Island from [store], every friendship domain read once ([FriendshipSnapshot]), and
         * the talked-to box flipped through [FriendshipProgress.toggleTalked] for the player [writePlayer] names when
         * the write runs.
         */
        fun forFarm(
                guideData: GuideData,
                store: FarmStore,
                farmId: Long,
                displayOptions: ListDisplayOptionsStore,
                playerId: String = ProgressScope.HOST,
                writePlayer: suspend () -> String
        ): FriendshipListModel {
            val progress = FriendshipProgress(store, farmId, playerId, writePlayer)
            val context = store.farms().map { farms -> farms.firstOrNull { it.id == farmId }?.context }
                    .filterNotNull().distinctUntilChanged()
            return FriendshipListModel(
                    villagers = flow { emit(guideData.villagers().rows) },
                    marriages = flow { emit(VillagerTables(guideData).marriages()) },
                    context = context,
                    friendship = progress.snapshot(),
                    displayOptions = displayOptions,
                    flipTalked = { id -> progress.toggleTalked(id) }
            )
        }
    }
}
