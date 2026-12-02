package com.pickledgames.stardewvalleyguide.skills

/**
 * The persisted ids of [SkillsDomains.PROFESSION_TOGGLES] (iOS `ProfessionToggle`,
 * `Packages/FarmStorage/Sources/FarmStorage/TrackerProgress.swift:64-84` at `034ccf35`). Every profession is a toggle,
 * [raw] = [ProfessionRow.id] (the in-game name lowercased). `artisan` and `tiller` shipped first on iOS and stay first;
 * the other 28 follow in the game's order. Raw ids are persisted: never change one.
 *
 * Every write to [SkillsDomains.PROFESSION_TOGGLES] goes through [SkillsProgress], under its per-farm-and-player lock.
 * A future single-toggle writer (Crops, Machines, Animals: iOS `HarvestCalculatorModel.swift:172-177`,
 * `MachineViewModels.swift:265`, `AnimalDetailViewModels.swift:236`) must too, never `FarmStore.setText` directly, or
 * its write can interleave with a choice's read-then-write and leave two branches chosen.
 */
enum class ProfessionToggle(val raw: String) {
    ARTISAN("artisan"), TILLER("tiller"),
    RANCHER("rancher"), COOPMASTER("coopmaster"), SHEPHERD("shepherd"), AGRICULTURIST("agriculturist"),
    MINER("miner"), BLACKSMITH("blacksmith"), PROSPECTOR("prospector"), GEOLOGIST("geologist"),
    EXCAVATOR("excavator"), GEMOLOGIST("gemologist"),
    FORESTER("forester"), LUMBERJACK("lumberjack"), TAPPER("tapper"), GATHERER("gatherer"), BOTANIST("botanist"),
    TRACKER("tracker"),
    FISHER("fisher"), ANGLER("angler"), PIRATE("pirate"), TRAPPER("trapper"), MARINER("mariner"),
    LUREMASTER("luremaster"),
    FIGHTER("fighter"), BRUTE("brute"), DEFENDER("defender"), SCOUT("scout"), ACROBAT("acrobat"),
    DESPERADO("desperado");

    companion object {
        /** The text stored for a profession the farm has; no text when it has not. */
        const val ON_VALUE = "on"

        fun fromRaw(raw: String): ProfessionToggle? = entries.firstOrNull { it.raw == raw }
    }
}
