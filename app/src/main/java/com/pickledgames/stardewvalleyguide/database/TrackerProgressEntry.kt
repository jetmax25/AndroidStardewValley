package com.pickledgames.stardewvalleyguide.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One entity's progress on one farm (table `tracker_progress`, DB v5, ASV-006): a copy of the live iOS V4 row
 * `SDTrackerEntry` (`SDModels.swift` at `034ccf35`) with three independent slots, [completed], [intValue] and
 * [textValue]. A row whose three slots are all empty is deleted, as on iOS.
 *
 * - [farmId]: `Farm.id` (iOS `farmKey`).
 * - [domain] / [entityId]: the tracker and the entity's stable id. The Community Center, Museum and fish domains and
 *   ids are ASV-008's (`assets/migration/v4_id_map.json`). One id per row: entity ids may contain a comma
 *   (`2500-bundle.2,500g`), so they are never comma-joined.
 * - [playerId]: `""` for the host's row and for a shared domain's row (iOS stores nil). Deviation: SQLite unique
 *   indexes treat NULLs as distinct, so a NULL would let a write add a second host row. Shared vs per-player is
 *   decided per domain in code (`farm.ProgressScope`), not stored.
 * - [updatedAt]: epoch milliseconds of the last write; null for a migrated row (iOS: rows written before V3 are null
 *   and count as the oldest).
 * - [uuid]: the row's identity, a random `java.util.UUID` string made when the row is first inserted (by the 4 -> 5
 *   migration or a write); an update keeps it (iOS `SDTrackerEntry.uuid`, a fresh `UUID()` per row).
 */
@Entity(
        tableName = "tracker_progress",
        indices = [Index(value = ["farmId", "domain", "entityId", "playerId"], unique = true)]
)
data class TrackerProgressEntry(
        @PrimaryKey(autoGenerate = true) val id: Long = 0,
        val farmId: Long,
        val domain: String,
        val entityId: String,
        val completed: Boolean = false,
        val intValue: Int? = null,
        val textValue: String? = null,
        val updatedAt: Long? = null,
        val playerId: String = "",
        val uuid: String
) {
    val isEmpty: Boolean get() = !completed && intValue == null && textValue == null
}

/**
 * A saved v4 checklist id with no tracker key (table `legacy_unmapped`, ASV-006): written by the 4 -> 5 migration for
 * every id or leftover piece `V4IdParser` and `v4_id_map.json` cannot map (for example the bare item names apps
 * 1.0/1.0.1 saved), and by the old screens' repositories when they check such an id. Never dropped; the old screens
 * keep reading it as checked. [v4Column] is the v4 `Farm` column the id came from (`communityCenterItems`,
 * `museumItems` or `fishes`); one id per row.
 */
@Entity(
        tableName = "legacy_unmapped",
        indices = [Index(value = ["farmId", "v4Column", "v4Id"], unique = true)]
)
data class LegacyUnmappedEntry(
        @PrimaryKey(autoGenerate = true) val id: Long = 0,
        val farmId: Long,
        val v4Column: String,
        val v4Id: String
)
