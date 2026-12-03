package com.pickledgames.stardewvalleyguide.farmcalc

import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import kotlin.math.ceil

/**
 * What speeds up one planting: a Speed-Gro fertilizer, the Agriculturist profession, and (paddy crops only) being
 * planted near water. Each is its `GrowthModifiers.json` row, or null when it does not apply;
 * [FarmCalcCatalog.growthModifiers] builds one. iOS `GrowthModifiers` at `034ccf35`.
 */
data class GrowthModifiers(
    val fertilizer: GrowthModifierRow? = null,
    val agriculturist: GrowthModifierRow? = null,
    val paddyNearWater: GrowthModifierRow? = null,
) {
    companion object {
        val NONE = GrowthModifiers()
    }
}

/**
 * Days from planting to a crop's first harvest, with the game's phase-reduction loop: a port of iOS
 * `GrowthCalculator` at `034ccf35` (`Packages/FarmCalc/Sources/FarmCalc/GrowthCalculator.swift`).
 *
 * 1. Zero-day phases are dropped first (some rows end in a `0` phase the game does not have).
 * 2. The speed is summed **in single precision** in the game's order: fertilizer, then Agriculturist, then paddy near
 *    water (paddy crops only), each `percent / 100` as a [Float] (0.1f, 0.25f, 0.33f, …).
 * 3. Days to remove = `ceil(total × speed)`, the product taken in double precision. That is why a 10-day crop with
 *    Speed-Gro loses **2** days: `10 × 0.1f = 1.0000000149…`.
 * 4. Up to three passes over the phases in order: take one day from every phase that is not the first, or is the
 *    first and longer than one day, until nothing is left to remove. There is no zero floor: a phase at 0 goes to −1
 *    and the removal still counts; a phase at or below 0 then adds no days.
 * 5. The growth time is the sum of the phases above 0. Regrowth is never shortened.
 */
object GrowthCalculator {

    /** Days from planting to the first harvest. */
    fun growthDays(crop: CropRow, modifiers: GrowthModifiers): Int =
        reducedPhases(crop.stages, speed(crop, modifiers)).sumOf { maxOf(0, it) }

    /** The single-precision speed the game applies (paddy near water counts only for a paddy crop). */
    fun speed(crop: CropRow, modifiers: GrowthModifiers): Float {
        var speed = 0f
        modifiers.fertilizer?.let { speed += fraction(it.speedPercent) }
        modifiers.agriculturist?.let { speed += fraction(it.speedPercent) }
        if (crop.isPaddy) modifiers.paddyNearWater?.let { speed += fraction(it.speedPercent) }
        return speed
    }

    /** The phases after the reduction loop (zero phases dropped first); entries may be 0 or −1. */
    fun reducedPhases(phaseTimes: List<Int>, speed: Float): List<Int> {
        val phases = phaseTimes.filter { it > 0 }.toMutableList()
        val total = phases.sum()
        // Widened to Double only for the multiply, as iOS `Double(total) * Double(speed)`.
        var daysToRemove = ceil(total.toDouble() * speed.toDouble()).toInt()
        var passes = 0
        while (daysToRemove > 0 && passes < 3) {
            for (index in phases.indices) {
                if (index > 0 || phases[index] > 1) {
                    phases[index] -= 1
                    daysToRemove -= 1
                }
                if (daysToRemove <= 0) break
            }
            passes += 1
        }
        return phases
    }

    private fun fraction(percent: Int): Float = percent.toFloat() / 100f
}
