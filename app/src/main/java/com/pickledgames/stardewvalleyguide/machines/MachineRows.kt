package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-460: the Machines table, typed through `GuideData.typedTable`. Field names are the JSON's; the types are iOS
// `GDMachine` (`Packages/GuideData/Sources/GuideData/GDMachines.swift` at `034ccf35`), the drop rule its
// `MachineRow.dto` (`PipelineRows.swift`) and the order `PipelineGuideDataLoader.cachedMachines` (by `inGameOrder`).
// The recipes are `farmcalc/MachineRecipeRows.kt` (ASV-416).

/** How a machine is obtained (iOS `GDMachine.Source.Kind`); [raw] is the JSON's. */
enum class MachineSourceKind(val raw: String) {
    CRAFTING("crafting"), SHOP("shop"), OTHER("other");

    companion object {
        fun fromRaw(raw: String): MachineSourceKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDMachine.Source`. */
data class MachineSource(
    val kind: MachineSourceKind,
    /** The recipe source in the app's words, e.g. "Crafting recipe learned at Farming level 8". */
    val text: String,
)

/** A machine: a big craftable from the wiki's Crafting page (iOS `GDMachine`). */
data class MachineRow(
    /** The machine's item id (a `(BC)` id); also what an "owned" flag is keyed by. */
    val id: String,
    val name: String,
    val source: MachineSource,
    /** The Crafting page's order, from 1. */
    val inGameOrder: Int,
)

/**
 * The Machines table in iOS `PipelineGuideDataLoader` order. Built with a plain constructor, as
 * `farmcalc.MachineRecipesTable` and `SkillsTables`; the instance keeps its sorted list after the first read (iOS
 * `lazy var cachedMachines`).
 *
 * Vanilla-only: content packs merge only Villagers, GiftTastes and Items (iOS `ContentPacks`), so the kept list cannot
 * go stale when the farm's packs change. Item names a feature shows still come from `itemGraph()`, never from here.
 */
class MachineTables(private val guideData: GuideData) {

    @Volatile
    private var machines: List<MachineRow>? = null

    /**
     * iOS `machines()`: a row whose source kind is not crafting, shop or other is dropped; the rest by `inGameOrder`.
     * Built once and kept. A file that cannot be read or decoded throws here (the Android [GuideData] convention),
     * where iOS reads no rows; a failure is not kept, so the next call retries. Two first readers at once may both
     * build; the lists are equal and the last write is kept.
     */
    suspend fun machines(): List<MachineRow> =
        machines ?: guideData.typedTable(MACHINES, MachineJson::class.java).rows
            .mapNotNull(MachineJson::toRow)
            .sortedBy { it.inGameOrder }
            .also { machines = it }

    /** `Machines.json` as parsed (iOS `MachineRow`): the kind stays a string so an unknown one drops the row. */
    internal data class MachineJson(val id: String, val name: String, val source: SourceJson, val inGameOrder: Int) {
        data class SourceJson(val kind: String, val text: String)

        /** iOS `MachineRow.dto`; null drops the row. */
        fun toRow(): MachineRow? {
            val kind = MachineSourceKind.fromRaw(source.kind) ?: return null
            return MachineRow(id, name, MachineSource(kind, source.text), inGameOrder)
        }
    }

    companion object {
        const val MACHINES = "Machines"
    }
}
