package com.pickledgames.stardewvalleyguide.goals

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.Season.FALL
import com.pickledgames.stardewvalleyguide.farm.Season.SPRING
import com.pickledgames.stardewvalleyguide.farm.Season.SUMMER
import com.pickledgames.stardewvalleyguide.farm.Season.WINTER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-610: a port of iOS `GoalPlannerTests` at `034ccf35`, by name. Game facts the stubs stand for (the wiki):
 * Pufferfish is a Summer fish, Clay is dug in every season, Parsnip is a Spring crop.
 */
class GoalPlannerTest {
    private val allSeasons = Season.entries.toSet()

    private val pufferfish = requirement("(O)128", "Pufferfish", setOf(SUMMER))
    private val clay = requirement("(O)330", "Clay", allSeasons)
    private val parsnip = requirement("(O)24", "Parsnip", setOf(SPRING))

    private val winterY1 = GoalDeadline(WINTER, 1)

    private fun requirement(
            id: String, name: String, seasons: Set<Season>, done: Boolean = false, group: String = "Bundle"
    ) = GoalRequirement("$group|$name", name, id, group, seasons, done)

    private fun date(day: Int, season: Season, year: Int = 1) = FarmDate(day = day, season = season, year = year)

    private fun plan(
            today: FarmDate, deadline: GoalDeadline?, requirements: List<GoalRequirement>,
            kind: GoalKind = GoalKind.COMMUNITY_CENTER, milestones: List<GoalMilestone> = emptyList()
    ) = GoalPlanner.plan(Goal(kind, deadline), today, requirements, milestones)

    private fun GoalPlan.planned() = seasons.flatMap { it.items }

    private fun GoalPlan.everyPlanned() = planned() + atRisk.map { it.requirement } + noKnownSource

    @Test
    fun aSummerOnlyFishGoesToSummerAndAnAllSeasonItemToToday() {
        val plan = plan(date(1, SPRING), winterY1, listOf(pufferfish, clay))
        assertEquals(listOf("Spring, Year 1", "Summer, Year 1"), plan.seasons.map { it.title })
        assertEquals(listOf(clay), plan.seasons[0].items)
        assertEquals(listOf(pufferfish), plan.seasons[1].items)
        assertEquals(emptyList<AtRiskRequirement>(), plan.atRisk)
        assertEquals(emptyList<GoalRequirement>(), plan.noKnownSource)
    }

    @Test
    fun aSpringOnlyCropOnFall1IsAtRiskNamingSpring() {
        val plan = plan(date(1, FALL), winterY1, listOf(parsnip, clay))
        assertEquals(listOf(parsnip), plan.atRisk.map { it.requirement })
        val risk = plan.atRisk.first()
        assertEquals(listOf(SPRING), risk.availableIn)
        assertEquals("Only in Spring; deadline is Winter 28, Year 1.", risk.reason)
        assertTrue("Spring" in risk.reason)
        assertEquals("the all-season item stays in today's season", listOf("Fall, Year 1"), plan.seasons.map { it.title })
        assertFalse("never a guessed season", parsnip in plan.planned())
    }

    @Test
    fun aRequirementWithNoKnownSourceIsInItsOwnGroup() {
        val unsourced = requirement("(O)0", "No source", emptySet())
        for (deadline in listOf(winterY1, null)) {
            val plan = plan(date(1, FALL), deadline, listOf(parsnip, unsourced))
            assertEquals(listOf(unsourced), plan.noKnownSource)
            assertFalse("never At risk", plan.atRisk.any { it.requirement == unsourced })
            assertFalse("never a guessed season", unsourced in plan.planned())
        }
        val late = plan(date(1, SPRING, 2), winterY1, listOf(unsourced))
        assertEquals(listOf(unsourced), late.noKnownSource)
        assertEquals(emptyList<AtRiskRequirement>(), late.atRisk)
    }

    @Test
    fun aCompletedRequirementIsAbsentFromEveryPart() {
        val doneFish = requirement("(O)128", "Pufferfish", setOf(SUMMER), done = true)
        val doneCrop = requirement("(O)24", "Parsnip", setOf(SPRING), done = true, group = "Other")
        val doneUnsourced = requirement("(O)0", "No source", emptySet(), done = true)
        val plan = plan(date(1, FALL), winterY1, listOf(doneFish, clay, doneCrop, doneUnsourced))
        assertEquals(listOf(clay), plan.everyPlanned())
    }

    @Test
    fun withNoDeadlineASeasonAlreadyPastGoesToNextYear() {
        val plan = plan(date(1, FALL), null, listOf(pufferfish, clay), kind = GoalKind.PERFECTION)
        assertEquals(listOf("Fall, Year 1", "Summer, Year 2"), plan.seasons.map { it.title })
        assertEquals(listOf(pufferfish), plan.seasons[1].items)
        assertEquals(emptyList<AtRiskRequirement>(), plan.atRisk)
    }

    @Test
    fun aPassedDeadlinePutsEverySourcedRequirementAtRisk() {
        val plan = plan(date(1, SPRING, 2), winterY1, listOf(clay, pufferfish))
        assertEquals(emptyList<SeasonBucket>(), plan.seasons)
        assertEquals(listOf(clay, pufferfish), plan.atRisk.map { it.requirement })
        assertEquals("The deadline, Winter 28, Year 1, has passed.", plan.atRisk.first().reason)
    }

    @Test
    fun theDeadlineSeasonCountsAndBucketsKeepTheSourceOrder() {
        val crystal = requirement("(O)414", "Crystal Fruit", setOf(WINTER))
        val holly = requirement("(O)283", "Holly", setOf(WINTER))
        val plan = plan(date(1, FALL), winterY1, listOf(holly, crystal))
        assertEquals(listOf("Winter, Year 1"), plan.seasons.map { it.title })
        assertEquals(listOf(holly, crystal), plan.seasons[0].items)
    }

    @Test
    fun thePlanIsDeterministic() {
        val rows = listOf(parsnip, pufferfish, clay)
        assertEquals(plan(date(9, SPRING), winterY1, rows), plan(date(9, SPRING), winterY1, rows))
    }

    @Test
    fun milestonesComeFromTheDataSource() {
        val obelisks = GoalMilestone("obelisks", "Obelisks on Farm", 1, 4)
        val plan = plan(date(1, SPRING), null, emptyList(), GoalKind.PERFECTION, listOf(obelisks))
        assertEquals(listOf(obelisks), plan.milestones)
        assertFalse(obelisks.isComplete)
    }

    /** Spring 5 is a Friday and Spring 6 a Saturday: no weekday rule. */
    @Test
    fun todayItemsAreTheCurrentBucketWithNoWeekdayRule() {
        val plan = plan(date(1, SPRING), winterY1, listOf(pufferfish, clay))
        assertEquals(listOf(clay), GoalPlanner.todayItems(plan, date(5, SPRING)))
        assertEquals(listOf(clay), GoalPlanner.todayItems(plan, date(6, SPRING)))
        assertEquals(listOf(pufferfish), GoalPlanner.todayItems(plan, date(1, SUMMER)))
        assertEquals("a bucket is one season of one year",
                emptyList<GoalRequirement>(), GoalPlanner.todayItems(plan, date(1, SPRING, 2)))
    }

    @Test
    fun kindsAndDefaults() {
        assertEquals(listOf("communityCenter", "perfection", "walnutRoom"), GoalKind.entries.map { it.raw })
        assertEquals(winterY1, Goal(GoalKind.COMMUNITY_CENTER).deadline)
        assertEquals(date(28, WINTER), winterY1.lastDay)
        assertNull(Goal(GoalKind.PERFECTION).deadline)
        assertNull(Goal(GoalKind.WALNUT_ROOM).deadline)
        assertEquals("Qi's Walnut Room", GoalKind.WALNUT_ROOM.title)
    }

    @Test
    fun reasonTextListsSeveralSeasons() {
        assertEquals("Spring, Summer and Fall", GoalText.seasons(listOf(SPRING, SUMMER, FALL)))
        assertEquals("Spring and Fall", GoalText.seasons(listOf(SPRING, FALL)))
    }

    /** Fall 1, Year 1 with the deadline Spring 28, Year 2: the window wraps into the next year. */
    @Test
    fun aDeadlineWindowWrapsIntoTheNextYear() {
        val crystalFruit = requirement("(O)414", "Crystal Fruit", setOf(WINTER))
        val plan = plan(date(1, FALL), GoalDeadline(SPRING, 2), listOf(parsnip, pufferfish, crystalFruit, clay))
        assertEquals(listOf("Fall, Year 1", "Winter, Year 1", "Spring, Year 2"), plan.seasons.map { it.title })
        assertEquals(listOf(listOf(clay), listOf(crystalFruit), listOf(parsnip)), plan.seasons.map { it.items })
        assertEquals(listOf(pufferfish), plan.atRisk.map { it.requirement })
        assertEquals("Only in Summer; deadline is Spring 28, Year 2.", plan.atRisk.first().reason)
        assertEquals(listOf(parsnip), GoalPlanner.todayItems(plan, date(1, SPRING, 2)))
        assertEquals(emptyList<GoalRequirement>(), GoalPlanner.todayItems(plan, date(1, SPRING)))
    }

    @Test
    fun aLockedRequirementIsNeverPlannedOrToday() {
        val lockedClay = GoalRequirement("w1", "Dig at the site", null, "Golden Walnuts", allSeasons, false,
                lockedReason = "Needs: Dig Site")
        val lockedUnsourced = GoalRequirement("w2", "A hidden one", null, "Golden Walnuts", emptySet(), false,
                lockedReason = "Needs: Island North")
        val lockedDone = GoalRequirement("w3", "Found", null, "Golden Walnuts", allSeasons, true,
                lockedReason = "Needs: Dig Site")
        val today = date(1, SPRING)
        val plan = plan(today, null, listOf(lockedClay, clay, lockedUnsourced, lockedDone), GoalKind.WALNUT_ROOM)
        assertEquals(listOf(lockedClay, lockedUnsourced), plan.locked)
        assertEquals(listOf(clay), plan.planned())
        assertEquals(emptyList<GoalRequirement>(), plan.noKnownSource)
        assertEquals(emptyList<AtRiskRequirement>(), plan.atRisk)
        assertEquals(listOf(clay), GoalPlanner.todayItems(plan, today))
    }

    @Test
    fun theGroupTextCarriesTheNote() {
        val row = GoalRequirement("a", "Coconut", null, "Exotic Foraging Bundle", emptySet(), false,
                groupNote = "any 5 of 9")
        assertEquals("Exotic Foraging Bundle · any 5 of 9", row.groupText)
        assertEquals("Bundle", clay.groupText)
    }
}
