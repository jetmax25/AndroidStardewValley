package com.pickledgames.stardewvalleyguide.guidedata

/**
 * The envelope every guide data table carries (`app/src/main/assets/guidedata/<Table>.json`).
 * The files are copied verbatim from the iOS app by `tools/sync_ios_content.py`; never edit them.
 * Envelope fields the app does not use (`generatedBy`, `meta`) are ignored.
 */
data class GuideTable<R>(
    val contentVersion: Int,
    val gameVersion: String,
    val schemaVersion: Int,
    val table: String,
    val rows: List<R>,
)

/** A table not typed yet: each row as parsed JSON (`Map`, `List`, `String`, `Double`, `Boolean`, `null`). */
typealias UntypedRow = Map<String, Any?>

/** `guidedata/MANIFEST.json`, written by the sync script. */
data class GuideDataManifest(
    val iosCommit: String,
    val contentVersion: Int,
    val gameVersion: String,
    /** Path relative to `guidedata/` → lowercase hex sha256. */
    val files: Map<String, String>,
)

/** The 0…3 quality prices some tables carry; any may be missing. */
data class QualityPrices(
    val base: Int?,
    val silver: Int?,
    val gold: Int?,
    val iridium: Int?,
)

/** One quality's sell price and restore values; `energy`/`health` are null where the food is inedible at that quality. */
data class StatRow(
    val price: Int?,
    val energy: Int?,
    val health: Int?,
)

data class QualityStats(
    val base: StatRow?,
    val silver: StatRow?,
    val gold: StatRow?,
    val iridium: StatRow?,
)

/** A time window in game time, e.g. 600 = 6 am, 2600 = 2 am. */
data class TimeRange(
    val start: Int,
    val end: Int,
)
