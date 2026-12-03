package com.pickledgames.stardewvalleyguide.farmcalc

// ASV-417: a port of iOS `BestUse.swift` at `034ccf35` (`Packages/FarmCalc/Sources/FarmCalc/`). "Best use of this
// item" (SVG-227): selling it raw against every machine output and depth-2 chain, by value per input unit. Gift value
// and bundle needs are not part of it.

/** iOS `BestUse`. */
object BestUse {
    /** One way to use one unit of the item (iOS `BestUse.Option`). */
    data class Option(
        /** Null for selling the item raw. */
        val machine: MachineOption?,
        /** Gold per input unit. */
        val value: Double,
        /** Days until it can be sold (0 for raw). */
        val days: Double,
        /** `(value − raw) / days`; null for raw. */
        val goldPerDay: Double?,
    ) {
        val isRaw: Boolean get() = machine == null

        /** `raw`, or the recipe ids joined by " > ". */
        val id: String get() = machine?.id ?: "raw"

        internal companion object {
            fun raw(value: Int): Option = Option(machine = null, value = value.toDouble(), days = 0.0, goldPerDay = null)

            fun processed(option: MachineOption): Option =
                Option(machine = option, value = option.value, days = option.days, goldPerDay = option.goldPerDay)
        }
    }

    /** The options that start with one machine (or raw), ranked by the best of them (iOS `BestUse.Entry`). */
    data class Entry(
        /** The first machine; null for the raw entry. */
        val machineItemId: String?,
        /** The entry's best option: its value per unit ranks the entry. */
        val best: Option,
        /** The machine on its own (null for raw). */
        val single: MachineOption?,
        /** The best depth-2 chain starting with this machine (Keg → Cask), if any. */
        val chain: MachineOption?,
        /** Every option of the entry, best first. */
        val options: List<Option>,
    ) {
        val isRaw: Boolean get() = machineItemId == null
    }

    /**
     * Every option — raw, each machine output, each depth-2 chain — best value per unit first; ties go to the shorter
     * time (raw, at 0 days, wins a tie), then the id. Raw is left out only when Items has no price for the item; an
     * item no machine takes gives just the raw option. Empty when Items has no such item.
     */
    fun allOptions(
        itemId: String,
        quality: CropQuality,
        artisan: Boolean,
        tiller: Boolean,
        catalog: FarmCalcCatalog,
    ): List<Option> {
        val item = catalog.items[itemId] ?: return emptyList()
        val options = mutableListOf<Option>()
        ProfitCalculator.rawValue(item, quality, tiller, catalog)?.let { options.add(Option.raw(it)) }
        MachineChainCalculator.outputs(itemId, quality, artisan, tiller, catalog).mapTo(options, Option::processed)
        MachineChainCalculator.chains(itemId, quality, artisan, tiller, catalog).mapTo(options, Option::processed)
        return sorted(options)
    }

    /**
     * The options grouped by first machine: one entry per first-step machine plus raw, ranked by each entry's best
     * value per unit (its single step or one of its chains), ties to the shorter time. For a fruit, Keg comes first,
     * with Keg → Cask as its [Entry.chain].
     */
    fun rank(
        itemId: String,
        quality: CropQuality,
        artisan: Boolean,
        tiller: Boolean,
        catalog: FarmCalcCatalog,
    ): List<Entry> {
        val options = allOptions(itemId, quality, artisan, tiller, catalog)
        // Insertion order is the first appearance of each key; `options` is sorted, so each group's first option is
        // its best and the key order is the entries' rank.
        val groups = LinkedHashMap<String?, MutableList<Option>>()
        for (option in options) {
            groups.getOrPut(option.machine?.firstMachineItemId) { mutableListOf() }.add(option)
        }
        return groups.map { (key, group) ->
            val machines = group.mapNotNull { it.machine }
            Entry(
                machineItemId = key,
                best = group[0],
                single = machines.firstOrNull { !it.isChain },
                chain = machines.firstOrNull { it.isChain },
                options = group,
            )
        }
    }

    /** Value desc, then days asc, then id asc (iOS `sorted`). */
    internal fun sorted(options: List<Option>): List<Option> = options.sortedWith { lhs, rhs ->
        when {
            lhs.value != rhs.value -> if (lhs.value > rhs.value) -1 else 1
            lhs.days != rhs.days -> if (lhs.days < rhs.days) -1 else 1
            else -> lhs.id.compareTo(rhs.id)
        }
    }
}
