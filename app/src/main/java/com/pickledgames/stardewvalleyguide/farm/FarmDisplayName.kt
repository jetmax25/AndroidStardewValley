package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.l10n.tr
import java.util.Locale

/**
 * The one farm-name formatter for the new UI: "Sunny Farm" for a farm named "Sunny". Empty or
 * `"Unnamed"` (the stored default) reads "Unnamed Farm"; a name already ending in "farm" (any case)
 * is shown as stored; any other name gets " Farm". The stored name never changes.
 *
 * iOS source: `Packages/FarmStorage/Sources/FarmStorage/FarmRecord+DisplayName.swift` (`displayName(for:)`).
 * Translated as iOS does (`Unnamed Farm`, `%@ Farm`); read it each time, never store it.
 */
fun farmDisplayName(name: String): String {
    if (name.isEmpty() || name == "Unnamed") return tr("Unnamed Farm")
    if (name.lowercase(Locale.ROOT).endsWith("farm")) return name
    return tr("%@ Farm", name)
}

/** [StoredFarm.name] through [farmDisplayName]. */
val StoredFarm.displayName: String get() = farmDisplayName(name)
