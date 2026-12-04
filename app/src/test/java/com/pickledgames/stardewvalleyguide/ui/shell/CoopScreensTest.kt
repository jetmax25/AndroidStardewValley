package com.pickledgames.stardewvalleyguide.ui.shell

import com.pickledgames.stardewvalleyguide.achievements.AchievementCounter
import com.pickledgames.stardewvalleyguide.achievements.AchievementsDomains
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.crops.CropsDomains
import com.pickledgames.stardewvalleyguide.equipment.EquipmentProgress
import com.pickledgames.stardewvalleyguide.extras.ExtrasDomains
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.monsters.MonsterReach
import com.pickledgames.stardewvalleyguide.notes.NotesStore
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.quests.QuestsDomains
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * ASV-407: the co-op mount table ([CoopScreen]), ported from iOS `CoopChromeTests` (`testTheMountTableFollowsProgressScope`,
 * `testEveryPerPlayerDomainAScreenReadsIsInItsSources`) and `ProgressScopeTableTests.testEveryDeclaredDomainIsClassified`
 * (`Packages/AppShell/Tests/AppShellTests/` at `034ccf35`).
 */
class CoopScreensTest {

    /** Every source is classified; a screen with any per-player source (and Today) gets the switcher, else the badge. */
    @Test
    fun testTheMountTableFollowsProgressScope() {
        for (screen in CoopScreen.entries) {
            for (domain in screen.sources) {
                assertTrue("$screen: $domain unclassified", ProgressScope.isClassified(domain))
            }
            val perPlayer = screen.sources.any { ProgressScope.of(it) == ProgressScope.PER_PLAYER }
            val expected = if (screen == CoopScreen.TODAY || perPlayer) CoopChromeKind.SWITCHER else CoopChromeKind.SHARED_BADGE
            assertEquals("$screen", expected, screen.chrome)
        }
        val switchers = CoopScreen.entries.filter { it.chrome == CoopChromeKind.SWITCHER }.toSet()
        assertEquals(
            setOf(
                CoopScreen.TODAY, CoopScreen.FRIENDSHIP, CoopScreen.SKILLS, CoopScreen.CRAFTING, CoopScreen.COOKING,
                CoopScreen.FISHING, CoopScreen.HEART_EVENTS, CoopScreen.ACHIEVEMENTS, CoopScreen.EQUIPMENT,
                CoopScreen.SECRET_NOTES, CoopScreen.BOOKS, CoopScreen.QUESTS, CoopScreen.MONSTERS, CoopScreen.BUILDINGS,
                CoopScreen.GINGER_ISLAND, CoopScreen.PERFECTION, CoopScreen.ANIMALS, CoopScreen.MACHINES, CoopScreen.CROPS,
            ),
            switchers,
        )
        assertEquals("6 shared trackers", 6, CoopScreen.entries.size - switchers.size)
        assertEquals("iOS's 25 screens", 25, CoopScreen.entries.size)
    }

    /**
     * Every per-player domain a screen's Android model reads is in that screen's sources, so no screen can show "Shared"
     * while it reads a player's own rows. iOS records the reads at run time; this list is the test's own, read off each
     * screen's Android model (the domain constants its package reads; a screen not built on Android yet lists iOS's
     * reads), and must grow with the model.
     */
    @Test
    fun testEveryPerPlayerDomainAScreenReadsIsInItsSources() {
        val missing = ANDROID_READS.flatMap { (screen, reads) ->
            reads.filter { ProgressScope.of(it) == ProgressScope.PER_PLAYER && it !in screen.sources }.map { "$screen: $it" }
        }
        assertEquals("per-player domains a screen reads but its sources omit", emptyList<String>(), missing)
        assertEquals("every screen has its reads listed", CoopScreen.entries.toSet(), ANDROID_READS.keys)
    }

    /**
     * Every tracker domain Android declares is in [ProgressScope]'s table (`ProgressScopeTableTests`): the named constants
     * each feature reads and writes, and every `const val` of the domain objects, so one added there is checked too.
     */
    @Test
    fun testEveryDeclaredDomainIsClassified() {
        val named = listOf(
            AchievementCounter.SKILL_LEVEL_DOMAIN, CraftingProgress.CRAFTING, CraftingProgress.CRAFTING_LEARNED,
            EquipmentProgress.DOMAIN, EquipmentProgress.MASTERY_DOMAIN, EradicationProgress.DOMAIN,
            MonsterReach.MINES_DOMAIN, CommunityCenterSlots.CC_REMIX, CoopRoster.DOMAIN, TodoStore.DOMAIN, NotesStore.DOMAIN,
            PerfectionTrackers.STARDROP, PerfectionTrackers.SHIPPED,
        )
        val objects = listOf(
            TrackerDomains, QuestsDomains, AchievementsDomains, CropsDomains, SecretNotesDomains, SkillsDomains, ExtrasDomains,
        )
        val declared = named + objects.flatMap(::constants)
        assertTrue("the domain objects declare their constants", declared.size > named.size + 20)
        val unclassified = declared.filterNot(ProgressScope::isClassified).distinct()
        assertEquals("declared domains missing from ProgressScope", emptyList<String>(), unclassified)
    }

    /** Every `static final String` constant of [holder]'s class (a Kotlin `object`'s `const val`s). */
    private fun constants(holder: Any): List<String> = holder.javaClass.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && Modifier.isFinal(it.modifiers) && it.type == String::class.java }
        .map { it.isAccessible = true; it.get(null) as String }

    private companion object {
        /** Each screen's reads on Android (the iOS-only screens: iOS's reads, until their sprint ports them). */
        val ANDROID_READS: Map<CoopScreen, List<String>> = mapOf(
            // FarmTodayDataSource: FriendshipProgress, HeartEventProgress, QuestsProgress; to-dos; plantings; CC slots.
            CoopScreen.TODAY to listOf(
                "friendshipHearts", "friendshipTalked", "friendshipGifts", "friendshipDating", "spouse",
                TrackerDomains.VILLAGER_EVENT_IDS, QuestsDomains.QUEST, QuestsDomains.SPECIAL_ORDER,
                QuestsDomains.ACTIVE_SPECIAL_ORDER, TodoStore.DOMAIN, CropsDomains.PLANTINGS, TrackerDomains.CC_STANDARD,
            ),
            CoopScreen.FRIENDSHIP to listOf(
                TrackerDomains.FRIENDSHIP_HEARTS, TrackerDomains.FRIENDSHIP_TALKED, TrackerDomains.FRIENDSHIP_GIFTS,
                TrackerDomains.FRIENDSHIP_DATING, TrackerDomains.SPOUSE,
            ),
            CoopScreen.SKILLS to listOf(SkillsDomains.SKILL_LEVEL, SkillsDomains.PROFESSION_TOGGLES, SkillsDomains.MASTERY),
            CoopScreen.CRAFTING to listOf(CraftingProgress.CRAFTING, CraftingProgress.CRAFTING_LEARNED),
            CoopScreen.COOKING to listOf(TrackerDomains.COOKED_DISHES),
            CoopScreen.FISHING to listOf(TrackerDomains.FISH),
            CoopScreen.HEART_EVENTS to listOf(
                TrackerDomains.VILLAGER_EVENT_IDS, TrackerDomains.FRIENDSHIP_HEARTS, TrackerDomains.SPOUSE,
            ),
            CoopScreen.ACHIEVEMENTS to listOf(
                AchievementsDomains.ACHIEVEMENT, CraftingProgress.CRAFTING, AchievementCounter.SKILL_LEVEL_DOMAIN,
            ),
            CoopScreen.EQUIPMENT to listOf(EquipmentProgress.DOMAIN, EquipmentProgress.MASTERY_DOMAIN),
            CoopScreen.SECRET_NOTES to listOf(SecretNotesDomains.SECRET_NOTE, SecretNotesDomains.SECRET_NOTE_SOLVED),
            CoopScreen.BOOKS to listOf(ExtrasDomains.BOOK_READ),
            CoopScreen.QUESTS to listOf(QuestsDomains.QUEST, QuestsDomains.SPECIAL_ORDER, QuestsDomains.ACTIVE_SPECIAL_ORDER),
            CoopScreen.MONSTERS to listOf(EradicationProgress.DOMAIN, MonsterReach.MINES_DOMAIN),
            CoopScreen.BUILDINGS to listOf("building", "toolUpgrade", "renovation", "buildingPlan"),
            CoopScreen.GINGER_ISLAND to listOf("walnuts", "parrotUnlocks", "fieldOffice", "journalScraps"),
            // PerfectionCalculator / PerfectionSource / NextBestStep: stardrops, shipped, hearts and spouse, fish, dishes,
            // museum, kills and skills; iOS's crafting and walnuts besides.
            CoopScreen.PERFECTION to listOf(
                PerfectionTrackers.STARDROP, PerfectionTrackers.SHIPPED, TrackerDomains.FRIENDSHIP_HEARTS,
                TrackerDomains.SPOUSE, TrackerDomains.FISH, TrackerDomains.COOKED_DISHES, TrackerDomains.MUSEUM,
                EradicationProgress.DOMAIN, SkillsDomains.SKILL_LEVEL, CraftingProgress.CRAFTING, "walnuts",
            ),
            CoopScreen.COMMUNITY_CENTER to listOf(
                CommunityCenterSlots.CC_REMIX, TrackerDomains.CC_REMIXED, TrackerDomains.JOJA, TrackerDomains.CC_STANDARD,
            ),
            CoopScreen.MUSEUM to listOf(TrackerDomains.MUSEUM),
            CoopScreen.ANIMALS to listOf("animals", "animalRoster", "animalChores", SkillsDomains.PROFESSION_TOGGLES),
            CoopScreen.MACHINES to listOf("machines", SkillsDomains.PROFESSION_TOGGLES),
            CoopScreen.CROPS to listOf(CropsDomains.PLANTINGS, SkillsDomains.PROFESSION_TOGGLES),
            CoopScreen.CAVE_GUIDE to listOf("mines", "skullLuck", "caveAreas", "volcano", "minesPrep", "skullCavern"),
            CoopScreen.RACCOON to listOf(ExtrasDomains.RACCOON_REQUEST),
            CoopScreen.FISH_PONDS to listOf(ExtrasDomains.FISH_POND),
            CoopScreen.CALENDAR to listOf("festivalBring"),
        )
    }
}
