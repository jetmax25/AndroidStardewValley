package com.pickledgames.stardewvalleyguide.database

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.pickledgames.stardewvalleyguide.migration.TrackerKey
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.migration.V4IdTestFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * DB v4 -> v5 and v3 -> v4 -> v5 on the committed seeds (ASV-006), validated against `schemas/.../5.json` by Room's
 * `MigrationTestHelper`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class Migration4To5Test {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), StardewDatabase::class.java)

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val map = V4IdMap.fromAssets(context)
    private val migrations = arrayOf(Migrations.migration3To4, Migration4To5 { map })

    /** Every key in `v4_id_map.json`, read from the JSON itself (not through `V4IdMap`). */
    private val everyMapKey: Set<TrackerKey> = V4IdTestFiles.COLUMNS.flatMap { column ->
        V4IdTestFiles.column(column).values.map { TrackerKey(it.getValue("domain"), it.getValue("entityId")) }
    }.toSet()

    private val unmappableIds: Set<Pair<String, String>> =
            V4IdTestFiles.unmappable.map { it.getValue("column") to it.getValue("v4Id") }.toSet()

    @Test
    fun everySeedMigratesToExactlyTheMapsKeys() {
        assertEquals("the seeds: 3 shapes x DB v4 and v3", 6, SeedDatabases.all.size)
        for (seed in SeedDatabases.all) {
            val name = "migrate-${seed.resource}"
            SeedDatabases.install(context, seed.resource, name)
            val before = farmColumns(name)
            assertEquals(seed.resource, seed.userVersion, userVersion(name))

            val db = helper.runMigrationsAndValidate(name, 5, true, *migrations)

            // Farm 1: the v4 seeds hold every v4 id, so their keys are every key in the map.
            val farm1 = keys(db, 1)
            if (seed.userVersion == 4) assertEquals(seed.resource, everyMapKey, farm1)
            assertEquals(seed.resource, SeedDatabases.keys(map, seed.farm1), farm1)
            assertEquals(seed.resource, unmappableIds, legacy(db, 1))
            // Farm 2 keeps only its own small set.
            assertEquals(seed.resource, SeedDatabases.keys(map, seed.farm2), keys(db, 2))
            assertEquals(seed.resource, emptySet<Pair<String, String>>(), legacy(db, 2))
            println("${seed.resource}: user_version ${seed.userVersion} -> 5, farm 1 ${farm1.size} keys " +
                    "(map: ${everyMapKey.size}), farm 2 ${keys(db, 2).size} keys, legacy_unmapped ${legacy(db, 1).size}")

            db.query("SELECT completed, intValue, textValue, updatedAt, playerId, uuid FROM tracker_progress").use { c ->
                val uuids = HashSet<String>()
                while (c.moveToNext()) {
                    assertEquals(1, c.getInt(0))
                    assertTrue(c.isNull(1) && c.isNull(2) && c.isNull(3))
                    assertEquals("", c.getString(4))
                    assertTrue(seed.resource, uuids.add(c.getString(5)))
                }
                assertEquals(seed.resource, farm1.size + keys(db, 2).size, uuids.size)
            }

            // Farms keep id and name; the old columns are untouched; the context has iOS's new-farm defaults.
            db.query("SELECT id, name, communityCenterItems, museumItems, fishes, day, season, year, route, " +
                    "remixedBundles, gingerIslandUnlocked, playerCount, enabledPacks FROM Farm ORDER BY id").use { c ->
                val after = mutableListOf<List<Any>>()
                while (c.moveToNext()) {
                    after += listOf(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4))
                    assertEquals(listOf<Any>(1, "spring", 1, "communityCenter", 0, 0, 1, "[]"),
                            listOf<Any>(c.getInt(5), c.getString(6), c.getInt(7), c.getString(8), c.getInt(9),
                                    c.getInt(10), c.getInt(11), c.getString(12)))
                }
                // 3 -> 4 renames inside the Community Center and Museum columns; 4 -> 5 writes none of them.
                val expectedColumns = if (seed.userVersion == 3) {
                    before.map { row ->
                        row.take(2) + listOf(ChecklistIdMigration.migrateSet(row[2] as String),
                                ChecklistIdMigration.migrateSet(row[3] as String), row[4])
                    }
                } else before
                assertEquals(seed.resource, expectedColumns, after)
                assertEquals(listOf("Every id", "Small farm"), after.map { it[1] })
            }
            db.close()
        }
    }

    @Test
    fun emptyAndBlankColumnsWriteNothingAndBareNamesAreKept() {
        val name = "migrate-edge"
        SeedDatabases.install(context, "seed.db", name)
        edit(name) { db ->
            // A v1.0/1.0.1 install saved Community Center ids as bare item names; a new farm's set is "" (", " after a save).
            db.execSQL("UPDATE Farm SET communityCenterItems = ',Parsnip,Wood,ParsnipSpring Crops Bundle' WHERE id = 1")
            db.execSQL("UPDATE Farm SET communityCenterItems = '', museumItems = '   ', fishes = ',' WHERE id = 2")
        }

        val db = helper.runMigrationsAndValidate(name, 5, true, *migrations)

        assertEquals(emptySet<TrackerKey>(), keys(db, 2))
        assertEquals(emptySet<Pair<String, String>>(), legacy(db, 2))
        assertEquals(setOf(V4IdMap.COMMUNITY_CENTER to "Parsnip", V4IdMap.COMMUNITY_CENTER to "Wood"), legacy(db, 1))
        val cc = keys(db, 1).filter { it.domain in map.domains.getValue(V4IdMap.COMMUNITY_CENTER) }.toSet()
        assertEquals(setOf(map.key(V4IdMap.COMMUNITY_CENTER, "ParsnipSpring Crops Bundle")), cc)
        db.close()
    }

    @Test
    fun theAppsOwnBuilderUpgradesAV3Install() {
        SeedDatabases.install(context, "seed.v3.db", "app-upgrade")
        val database = StardewDatabase.build(context, "app-upgrade")
        val rows = SeedDatabases.offMain { database.getTrackerProgressDao().allRows(1) }
        assertEquals(SeedDatabases.keys(map, SeedDatabases.v3Ids), rows.map { TrackerKey(it.domain, it.entityId) }.toSet())
        assertEquals(5, SeedDatabases.offMain { database.openHelper.readableDatabase.version })
        database.close()
    }

    private fun keys(db: SupportSQLiteDatabase, farmId: Long): Set<TrackerKey> {
        val out = HashSet<TrackerKey>()
        db.query("SELECT domain, entityId FROM tracker_progress WHERE farmId = ?", arrayOf<Any>(farmId)).use { c ->
            while (c.moveToNext()) assertTrue("one row per key", out.add(TrackerKey(c.getString(0), c.getString(1))))
        }
        return out
    }

    private fun legacy(db: SupportSQLiteDatabase, farmId: Long): Set<Pair<String, String>> {
        val out = HashSet<Pair<String, String>>()
        db.query("SELECT v4Column, v4Id FROM legacy_unmapped WHERE farmId = ?", arrayOf<Any>(farmId)).use { c ->
            while (c.moveToNext()) out += c.getString(0) to c.getString(1)
        }
        return out
    }

    private fun <T> withRaw(name: String, block: (SQLiteDatabase) -> T): T {
        val db = SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE)
        return try {
            block(db)
        } finally {
            db.close()
        }
    }

    private fun edit(name: String, block: (SQLiteDatabase) -> Unit) = withRaw(name, block)

    private fun userVersion(name: String): Int = withRaw(name) { it.version }

    private fun farmColumns(name: String): List<List<Any>> = withRaw(name) { db ->
        db.rawQuery("SELECT id, name, communityCenterItems, museumItems, fishes FROM Farm ORDER BY id", null).use { c ->
            val rows = mutableListOf<List<Any>>()
            while (c.moveToNext()) rows += listOf(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4))
            rows
        }
    }
}
