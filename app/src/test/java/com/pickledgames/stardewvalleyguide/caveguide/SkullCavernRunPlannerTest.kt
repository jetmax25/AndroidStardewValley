package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * iOS `CaveAreaFixtures.planner(_:)` (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/CaveAreaFixtures.swift:27-30`
 * at `034ccf35`), beside the planner's tests: a planner over the fixture's Qi targets.
 */
fun CaveAreaFixtures.planner(constants: SkullCavernPlannerConstants = CaveAreaFixtures.constants): SkullCavernRunPlanner =
    SkullCavernRunPlanner(constants, qiTargets)

/**
 * ASV-572: [SkullCavernRunPlanner], all 18 cases of iOS `SkullCavernRunPlannerTests`
 * (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/SkullCavernRunPlannerTests.swift` at `034ccf35`), with iOS's
 * numbers (`Int.max` is `Long.MAX_VALUE`). The real-table cases read the bundled `guidedata/` through [CaveAreaTables].
 */
class SkullCavernRunPlannerTest {

    private val tables by lazy { runBlocking { CaveAreaTables.of(GuideDataTestFiles.guideData()) } }

    private fun realConstants(): SkullCavernPlannerConstants {
        val constants = tables.skullCavernPlannerConstants
        assertNotNull(constants)
        return constants!!
    }

    // AC1 (fixture constants)

    @Test
    fun neutralLuckTenStaircasesSixBombs() {
        val estimate = CaveAreaFixtures.planner().estimate(RunKit(luck = LuckTier.NEUTRAL, staircases = 10, bombs = 6))
        assertEquals(10L, estimate.staircaseFloors)
        assertEquals(12L, estimate.cherryEquivalents)
        assertEquals("12 / 3", 4L, estimate.explosiveFloors)
        assertEquals(14L, estimate.estimatedFloor)
    }

    @Test
    fun veryGoodLuckSameKit() {
        val estimate = CaveAreaFixtures.planner().estimate(RunKit(luck = LuckTier.VERY_GOOD, staircases = 10, bombs = 6))
        assertEquals("12 / 2", 6L, estimate.explosiveFloors)
        assertEquals(16L, estimate.estimatedFloor)
    }

    @Test
    fun zeroKit() {
        val estimate = CaveAreaFixtures.planner().estimate(RunKit.EMPTY)
        assertEquals(0L, estimate.staircaseFloors)
        assertEquals(0L, estimate.explosiveFloors)
        assertEquals(0L, estimate.estimatedFloor)
        assertFalse("no floors, no food needed", estimate.foodWarning)
    }

    @Test
    fun everyExplosiveIsWeightedAndDivisionRoundsDown() {
        // 1×1 + 2×2 + 1×4 = 9 equivalents; 9 / 2 = 4.5 → 4.
        val estimate = CaveAreaFixtures.planner()
            .estimate(RunKit(luck = LuckTier.GOOD, cherryBombs = 1, bombs = 2, megaBombs = 1))
        assertEquals(9L, estimate.cherryEquivalents)
        assertEquals(4L, estimate.explosiveFloors)
        assertEquals(4L, estimate.estimatedFloor)
        assertEquals(5, estimate.breakdown.size)
        assertTrue("the arithmetic is visible", estimate.breakdown.any { "9 ÷ 2" in it })
    }

    @Test
    fun negativeCountsReadAsZero() {
        val estimate = CaveAreaFixtures.planner().estimate(RunKit(staircases = -3, bombs = -6))
        assertEquals(0L, estimate.estimatedFloor)
    }

    /** iOS review fix B1/V3: every count, food included, reads below zero as zero. */
    @Test
    fun negativeExplosivesAndFoodReadAsZero() {
        val estimate = CaveAreaFixtures.planner()
            .estimate(RunKit(cherryBombs = -2, bombs = 0, megaBombs = -5, foodServings = -1))
        assertEquals(0L, estimate.cherryEquivalents)
        assertEquals(0L, estimate.estimatedFloor)
        assertEquals(0L, estimate.recommendedFoodServings)
        assertFalse("-1 servings is 0 servings: nothing recommended, nothing missing", estimate.foodWarning)
        assertTrue(estimate.breakdown.any { "0 packed" in it })
        // Negative explosives must not cancel positive ones.
        val mixed = CaveAreaFixtures.planner()
            .estimate(RunKit(luck = LuckTier.NEUTRAL, cherryBombs = -9, bombs = 6, megaBombs = -1))
        assertEquals(12L, mixed.cherryEquivalents)
    }

    /** iOS review fix V4/V5: broken constants (the validator forbids them) give no explosive floors and no crash. */
    @Test
    fun zeroDivisorGivesNoExplosiveFloors() {
        val broken = CaveAreaFixtures.constants.copy(
            cherryEquivalentsPerFloor = mapOf(
                LuckTier.VERY_GOOD to 2, LuckTier.GOOD to 2, LuckTier.NEUTRAL to 0, LuckTier.BAD to 4, LuckTier.VERY_BAD to 4,
            ),
        )
        val estimate = CaveAreaFixtures.planner(broken).estimate(RunKit(luck = LuckTier.NEUTRAL, staircases = 3, bombs = 6))
        assertEquals(0L, estimate.explosiveFloors)
        assertEquals(3L, estimate.estimatedFloor)
    }

    @Test
    fun missingTierAndMissingWeightAreSafe() {
        val noTier = CaveAreaFixtures.constants.copy(
            cherryEquivalentsPerFloor = mapOf(
                LuckTier.VERY_GOOD to 2, LuckTier.GOOD to 2, LuckTier.BAD to 4, LuckTier.VERY_BAD to 4,
            ),
        )
        val missingTier = CaveAreaFixtures.planner(noTier).estimate(RunKit(luck = LuckTier.NEUTRAL, staircases = 2, bombs = 6))
        assertEquals(0L, missingTier.explosiveFloors)
        assertEquals(2L, missingTier.estimatedFloor)

        val noBomb = CaveAreaFixtures.constants.copy(
            explosiveWeights = mapOf(
                SkullCavernPlannerConstants.Explosive.CHERRY_BOMB to 1,
                SkullCavernPlannerConstants.Explosive.MEGA_BOMB to 4,
            ),
        )
        val missingWeight = CaveAreaFixtures.planner(noBomb).estimate(RunKit(luck = LuckTier.NEUTRAL, bombs = 6))
        assertEquals("a missing weight counts as zero", 0L, missingWeight.cherryEquivalents)
        assertEquals(0L, missingWeight.explosiveFloors)
    }

    // Gate patch 3: real constants and per-tier mapping

    @Test
    fun demoKitOverRealConstants() {
        val constants = realConstants()
        assertTrue(constants.isAppEstimate)
        val planner = SkullCavernRunPlanner(constants, tables.qiFloorTargets)
        assertEquals(14L, planner.estimate(RunKit(luck = LuckTier.NEUTRAL, staircases = 10, bombs = 6)).estimatedFloor)
    }

    @Test
    fun eachTierReadsItsOwnEntry() {
        val planner = CaveAreaFixtures.planner(CaveAreaFixtures.distinctTierConstants)
        // 6 bombs = 12 equivalents; divisors 1, 2, 3, 4, 6.
        val expected = mapOf(
            LuckTier.VERY_GOOD to 12L, LuckTier.GOOD to 6L, LuckTier.NEUTRAL to 4L, LuckTier.BAD to 3L, LuckTier.VERY_BAD to 2L,
        )
        for (tier in LuckTier.entries) {
            assertEquals("$tier", expected[tier], planner.estimate(RunKit(luck = tier, bombs = 6)).explosiveFloors)
        }
        assertEquals("the fixture's answers are distinct", LuckTier.entries.size, expected.values.toSet().size)
    }

    // AC2: Qi verdicts

    @Test
    fun qiVerdictThresholds() {
        val planner = CaveAreaFixtures.planner()
        assertEquals("only Skull Cavern targets", listOf("target-25"), planner.qiTargets.map { it.id })
        for ((floors, verdict) in listOf(25L to QiVerdict.ON_TRACK, 20L to QiVerdict.STRETCH, 19L to QiVerdict.SHORT)) {
            val estimate = planner.estimate(RunKit(staircases = floors))
            assertEquals("estimate $floors", listOf(verdict), estimate.qiVerdicts.map { it.verdict })
        }
        assertEquals(QiVerdict.ON_TRACK, SkullCavernRunPlanner.verdict(estimate = 26, target = 25))
    }

    @Test
    fun qiVerdictsOverRealRows() {
        val rows = tables.qiFloorTargets
        val skull = rows.filter { it.cave == QiFloorTarget.Cave.SKULL_CAVERN }
        assertFalse(skull.isEmpty())
        assertTrue("the real table has a non-Skull row to exclude", rows.any { it.cave != QiFloorTarget.Cave.SKULL_CAVERN })
        val planner = SkullCavernRunPlanner(realConstants(), rows)
        val estimate = planner.estimate(RunKit(staircases = 20))
        assertEquals(skull.map { it.id }, estimate.qiVerdicts.map { it.target.id })
        for (verdict in estimate.qiVerdicts) {
            assertEquals(SkullCavernRunPlanner.verdict(20, verdict.target.targetFloor.toLong()), verdict.verdict)
        }
        // Qi's Challenge asks for floor 25: 20 is a stretch.
        assertEquals(QiVerdict.STRETCH, estimate.qiVerdicts.firstOrNull { it.target.id == "qis-challenge" }?.verdict)
    }

    // AC3: food warning

    @Test
    fun foodWarning() {
        val planner = CaveAreaFixtures.planner()
        val three = planner.estimate(RunKit(staircases = 31, foodServings = 3))
        assertEquals(31L, three.estimatedFloor)
        assertEquals("ceil(31 / 10)", 4L, three.recommendedFoodServings)
        assertTrue(three.foodWarning)
        assertFalse(planner.estimate(RunKit(staircases = 31, foodServings = 4)).foodWarning)
        assertFalse("exactly 30 needs 3", planner.estimate(RunKit(staircases = 30, foodServings = 3)).foodWarning)
    }

    // iOS SVG-495: very large kits saturate instead of overflowing

    /** iOS SVG-495 AC1: `Int.max / 2` in all five count fields at once returns; every sum saturates at the max. */
    @Test
    fun hugeCountsInEveryFieldSaturate() {
        val huge = Long.MAX_VALUE / 2
        val estimate = CaveAreaFixtures.planner().estimate(
            RunKit(
                luck = LuckTier.NEUTRAL, staircases = huge, cherryBombs = huge, bombs = huge, megaBombs = huge,
                foodServings = huge,
            ),
        )
        assertEquals(huge, estimate.staircaseFloors)
        assertEquals("Σ weight × count saturates", Long.MAX_VALUE, estimate.cherryEquivalents)
        assertEquals(Long.MAX_VALUE / 3, estimate.explosiveFloors)
        val floor = huge + Long.MAX_VALUE / 3
        assertEquals(floor, estimate.estimatedFloor)
        assertEquals("ceil(floor / 10); floor % 10 != 0", floor / 10 + 1, estimate.recommendedFoodServings)
        assertFalse("Int.max / 2 servings cover it", estimate.foodWarning)
        assertEquals(listOf(QiVerdict.ON_TRACK), estimate.qiVerdicts.map { it.verdict })
        // staircases + explosive floors itself overflows here: it saturates.
        val maxed = CaveAreaFixtures.planner()
            .estimate(RunKit(luck = LuckTier.VERY_GOOD, staircases = Long.MAX_VALUE, megaBombs = Long.MAX_VALUE))
        assertEquals("staircases + explosive floors saturates", Long.MAX_VALUE, maxed.estimatedFloor)
        assertEquals("ceil(Int.max / 10) without overflow", Long.MAX_VALUE / 10 + 1, maxed.recommendedFoodServings)
        assertTrue(maxed.foodWarning)
    }

    /** iOS SVG-495 AC1: `megaBombs` alone at `Int.max / 2` (weight 4) returns. */
    @Test
    fun hugeMegaBombsAloneSaturate() {
        val estimate = CaveAreaFixtures.planner().estimate(RunKit(luck = LuckTier.NEUTRAL, megaBombs = Long.MAX_VALUE / 2))
        assertEquals(Long.MAX_VALUE, estimate.cherryEquivalents)
        assertEquals(Long.MAX_VALUE / 3, estimate.explosiveFloors)
        assertEquals(Long.MAX_VALUE / 3, estimate.estimatedFloor)
    }

    /** iOS SVG-495 AC2 (first half): such an estimate is on track for every real Skull Cavern Qi target. */
    @Test
    fun hugeKitIsOnTrackForEveryRealQiTarget() {
        val planner = SkullCavernRunPlanner(realConstants(), tables.qiFloorTargets)
        val huge = Long.MAX_VALUE / 2
        val estimate = planner.estimate(
            RunKit(
                luck = LuckTier.NEUTRAL, staircases = huge, cherryBombs = huge, bombs = huge, megaBombs = huge,
                foodServings = huge,
            ),
        )
        assertFalse(estimate.qiVerdicts.isEmpty())
        assertEquals(planner.qiTargets.map { it.id }, estimate.qiVerdicts.map { it.target.id })
        assertTrue(estimate.qiVerdicts.all { it.verdict == QiVerdict.ON_TRACK })
    }

    /**
     * iOS SVG-495 AC2 (second half): an estimate below a target greater than `Int.max / 5` reaches the
     * `estimate × 5 ≥ target × 4` comparison without overflowing, and the verdict stays exact.
     *
     * Android's [QiFloorTarget.targetFloor] is the table's `Int`, so the planner-path half uses the largest target a
     * row holds (`Int.MAX_VALUE / 2`); the `Long` overflow iOS's row exercises (`Int.max / 2`, where `estimate × 5`
     * alone overflows) is pinned through [SkullCavernRunPlanner.verdict] directly, the function the planner calls.
     */
    @Test
    fun verdictBelowAHugeTargetDoesNotTrap() {
        val rowTarget = Int.MAX_VALUE / 2
        val planner = SkullCavernRunPlanner(
            CaveAreaFixtures.constants, listOf(CaveAreaFixtures.qi("huge", QiFloorTarget.Cave.SKULL_CAVERN, floor = rowTarget)),
        )
        // Just below the target: 80% is met (stretch).
        assertEquals(
            listOf(QiVerdict.STRETCH),
            planner.estimate(RunKit(staircases = rowTarget - 1L)).qiVerdicts.map { it.verdict },
        )
        // iOS's target, Int.max / 2: just below it, estimate × 5 alone would overflow.
        val target = Long.MAX_VALUE / 2
        assertEquals(QiVerdict.STRETCH, SkullCavernRunPlanner.verdict(estimate = target - 1, target = target))
        // Exactly 80% of a huge target and one below it (target × 4 would overflow).
        val big = (Long.MAX_VALUE / 5) * 5
        assertEquals(QiVerdict.STRETCH, SkullCavernRunPlanner.verdict(estimate = big / 5 * 4, target = big))
        assertEquals(QiVerdict.SHORT, SkullCavernRunPlanner.verdict(estimate = big / 5 * 4 - 1, target = big))
        assertEquals(QiVerdict.SHORT, SkullCavernRunPlanner.verdict(estimate = 0, target = Long.MAX_VALUE))
        assertEquals(QiVerdict.STRETCH, SkullCavernRunPlanner.verdict(estimate = Long.MAX_VALUE - 1, target = Long.MAX_VALUE))
    }

    /** iOS SVG-495: the helpers saturate in both directions and are exact otherwise. */
    @Test
    fun saturatingHelpers() {
        assertEquals(5L, SkullCavernRunPlanner.saturatingAdd(2, 3))
        assertEquals(Long.MAX_VALUE, SkullCavernRunPlanner.saturatingAdd(Long.MAX_VALUE, 1))
        assertEquals(Long.MIN_VALUE, SkullCavernRunPlanner.saturatingAdd(Long.MIN_VALUE, -1))
        assertEquals(24L, SkullCavernRunPlanner.saturatingMultiply(4, 6))
        assertEquals(Long.MAX_VALUE, SkullCavernRunPlanner.saturatingMultiply(4, Long.MAX_VALUE / 2))
        assertEquals(Long.MIN_VALUE, SkullCavernRunPlanner.saturatingMultiply(-4, Long.MAX_VALUE / 2))
        assertEquals(Long.MAX_VALUE, SkullCavernRunPlanner.saturatingMultiply(-4, -(Long.MAX_VALUE / 2)))
        assertEquals(Long.MAX_VALUE / 10 + 1, SkullCavernRunPlanner.recommendedServings(Long.MAX_VALUE))
        assertEquals(3L, SkullCavernRunPlanner.recommendedServings(30))
        assertEquals(4L, SkullCavernRunPlanner.recommendedServings(31))
    }
}
