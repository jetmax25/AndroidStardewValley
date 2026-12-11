package com.pickledgames.stardewvalleyguide.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitcherPlayer
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

/** Which co-op item a screen's bar carries (iOS `CoopChrome`): the player switcher, or the Shared badge. */
enum class CoopChromeKind { SWITCHER, SHARED_BADGE }

/**
 * A screen that shows progress, and the tracker domains it is stored in (ASV-407): iOS `CoopScreen`
 * (`Packages/AppShell/Sources/AppShell/AppShellCoop.swift`, at `034ccf35`), in its order. Its [chrome] follows
 * [ProgressScope] (the single table): the switcher when any source is per-player (Today always), else the Shared badge.
 * Features set nothing: the screen's bar asks [rememberCoopChrome] (mounted by ASV-411, 412, 413 and sprint 6b's 481).
 *
 * Sources are Android's domain names: iOS's `SDFarm` columns are Android's domains ([TrackerDomains.FISH] for
 * `fishNames`, [TrackerDomains.COOKED_DISHES] for `eventIds`, [TrackerDomains.VILLAGER_EVENT_IDS]), and iOS's `.world`
 * (the Community Center's bundles and the museum's donations, shared) is [TrackerDomains.CC_STANDARD] and
 * [TrackerDomains.MUSEUM]. A screen also lists every per-player domain its Android model reads beyond iOS's list
 * (Today's hearts, dating, heart events and quests; Achievements' skill levels; Equipment's masteries; Perfection's kills), so
 * no screen can show "Shared" while it reads a player's own rows (`CoopScreensTest`); none of them changes a chrome.
 */
enum class CoopScreen(val sources: List<String>) {
    TODAY(
        listOf(
            "friendshipTalked", "friendshipGifts", "spouse", "todo",
            // Android's Today also reads these per-player rows (FarmTodayDataSource's FriendshipProgress: hearts and
            // dating; heart events seen; quests).
            "friendshipHearts", "friendshipDating", TrackerDomains.VILLAGER_EVENT_IDS, "quest",
        ),
    ),
    FRIENDSHIP(listOf("friendshipHearts", "friendshipTalked", "friendshipGifts", "friendshipDating", "spouse")),
    SKILLS(listOf("skillLevel", "professionToggles", "mastery")),
    CRAFTING(listOf("crafting", "craftingLearned")),
    COOKING(listOf(TrackerDomains.COOKED_DISHES)),
    FISHING(listOf(TrackerDomains.FISH)),
    HEART_EVENTS(listOf(TrackerDomains.VILLAGER_EVENT_IDS, "friendshipHearts", "spouse")),
    // Android's achievement counter also reads the skill levels (AchievementCounter.SKILL_LEVEL_DOMAIN).
    ACHIEVEMENTS(listOf("achievement", "crafting", "skillLevel")),
    // Android's equipment page also reads the combat mastery (EquipmentProgress.MASTERY_DOMAIN).
    EQUIPMENT(listOf("equipmentOwned", "mastery")),
    SECRET_NOTES(listOf("secretNote", "secretNoteSolved")),
    BOOKS(listOf("bookRead")),
    QUESTS(listOf("quest", "specialOrder", "activeSpecialOrder")),
    MONSTERS(listOf("eradication", "mines")),
    BUILDINGS(listOf("building", "toolUpgrade", "renovation", "buildingPlan")),
    GINGER_ISLAND(listOf("walnuts", "parrotUnlocks", "fieldOffice", "journalScraps")),
    PERFECTION(
        listOf(
            "stardrop", "shipped", "friendshipHearts", "spouse", "crafting", "skillLevel", "walnuts",
            TrackerDomains.FISH, TrackerDomains.COOKED_DISHES, TrackerDomains.CC_STANDARD, TrackerDomains.MUSEUM,
            // Android's Perfection also reads the kills (PerfectionCalculator: EradicationProgress).
            "eradication",
        ),
    ),
    COMMUNITY_CENTER(listOf("ccRemix", TrackerDomains.CC_REMIXED, TrackerDomains.JOJA, TrackerDomains.CC_STANDARD)),
    MUSEUM(listOf(TrackerDomains.MUSEUM)),
    ANIMALS(listOf("animals", "animalRoster", "animalChores", "professionToggles")),
    MACHINES(listOf("machines", "professionToggles")),
    CROPS(listOf("plantings", "professionToggles")),
    CAVE_GUIDE(listOf("mines", "skullLuck", "caveAreas", "volcano", "minesPrep", "skullCavern")),
    // The Giant Stump gate reads every player (CoopPlayers.anyPlayerHasCompleted), so the screen stays shared.
    RACCOON(listOf("raccoonRequest")),
    FISH_PONDS(listOf("fishPond")),
    CALENDAR(listOf("festivalBring"));

    /** The switcher when any of this screen's progress is a player's own (Today always), else the Shared badge. */
    val chrome: CoopChromeKind
        get() = if (this == TODAY || sources.any { ProgressScope.of(it) == ProgressScope.PER_PLAYER }) {
            CoopChromeKind.SWITCHER
        } else {
            CoopChromeKind.SHARED_BADGE
        }
}

/**
 * [screen]'s co-op bar item for `StardewBarTitle(coop = …)` (ASV-407, iOS `installCoopChrome`): null with no co-op
 * service ([ShellEnvironment.coop], a host with no shell), with no farm, or on a farm with one player, so a
 * single-player farm's bar draws as before; otherwise the switcher or the Shared badge ([CoopScreen.chrome]).
 *
 * The switcher lists the current farm's roster ([CoopPlayers.players]: host first) with the viewed player
 * ([ShellEnvironment.viewedPlayer]) checked, re-read on every roster change, switch or farm switch. Choosing another
 * player views them on this device ([CoopPlayers.setViewedPlayer] on the farm current **at the choice**), never a
 * check-off, and never the farm row (no day hook). The shell then pops the other tabs to their roots
 * ([StardewShell]), and the visible screen re-keys its source on the farm's own `CoopPlayers.viewedPlayer(farmId)`
 * (through `ChecklistPlayer`, ASV-496); only this switcher reads [ShellEnvironment.viewedPlayer] (the tab-pop watch
 * reads the farm's own `viewedPlayer(farmId)`, ASV-547).
 *
 * A co-op screen's **writes** never take the player this draws: they call `CoopPlayers.viewedPlayerId(farmId)` at
 * write time.
 */
@Composable
fun rememberCoopChrome(screen: CoopScreen): CoopChrome? {
    val environment = LocalShellEnvironment.current
    val coop = environment.coop
    val store = environment.farmStore
    val farmId by remember(store) { store.currentFarmId() }.collectAsState(initial = null)
    val viewed by environment.viewedPlayer.collectAsState()
    val id = farmId
    val players by remember(coop, id) {
        if (coop == null || id == null) flowOf(emptyList()) else coop.players(id)
    }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    if (coop == null || id == null || players.size <= 1) return null
    return when (screen.chrome) {
        CoopChromeKind.SHARED_BADGE -> CoopChrome.SharedBadge
        CoopChromeKind.SWITCHER -> {
            val current = players.firstOrNull { PlayerRecord.progressPlayerId(it, id) == viewed } ?: players.first()
            CoopChrome.Switcher(
                players = players.map { StardewSwitcherPlayer(it.id, it.displayName) },
                currentId = current.id,
                onSelect = { chosen -> scope.launchEdit { switchPlayer(coop, environment, chosen) } },
            )
        }
    }
}

/** Views [playerId] on the farm current now (iOS `switchPlayer`); a player removed meanwhile changes nothing. */
private suspend fun switchPlayer(coop: CoopPlayers, environment: ShellEnvironment, playerId: String) {
    val farmId = environment.farmStore.currentFarmId().first() ?: return
    coop.setViewedPlayer(farmId, playerId)
}
