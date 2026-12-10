package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ImportHooks
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-480: the co-op half of the import's wiring below the screen. Ports iOS `SaveImportCoopWiringTests` at `034ccf35`
 * (`Packages/AppShell/Tests/AppShellTests/SaveImportCoopWiringTests.swift`) by name: the host's state is read from the
 * host's rows whoever is viewed, the farm's co-op players are offered to the import by `UniqueMultiplayerID`
 * ([SaveImportFarmState.knownCoopPlayers]), and the farmhands go through the one apply and "Create New Farm from Save".
 * iOS's fakes (`ReadOnlyCoopFake`, the harness's ad hooks) are the real roster rows and [ImportHooks] here.
 *
 * In-memory Room through [RoomTestDb] (A15); every wait is bounded by [withTimeout].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SaveImportCoopWiringTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences =
        context.getSharedPreferences("save-import-coop-wiring-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val reader = SaveImportFarmState(store, guideData)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())

    @After
    fun clear() {
        store.importHooks = null
        preferences.edit().clear().commit()
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { block() } }

    private val mapping: SaveImportMapping by lazy { blocking { SaveImportMappingBuilder.mapping(guideData) } }

    private fun fish(id: String): String = mapping.fish.getValue(id)

    private suspend fun farm(): Long {
        store.ensureFirstFarm()
        return store.currentFarm().first()!!.id
    }

    /** iOS's `Players`: the host, Ben (`farmhand-111`, "Benny", `111`) and Cleo (`p-manual`, no save id). */
    private suspend fun players(farmId: Long) {
        coop.addPlayer(farmId, PlayerRecord(BEN, "Benny", false, "111"))
        coop.addPlayer(farmId, PlayerRecord("p-manual", "Cleo"))
    }

    /** A removed roster row: [record]'s text, tombstoned. */
    private suspend fun removed(
        farmId: Long,
        id: String,
        record: PlayerRecord,
    ) {
        store.setText(farmId, CoopRoster.DOMAIN, id, CoopRoster.encode(record))
        store.setCompleted(farmId, CoopRoster.DOMAIN, id, true)
    }

    /** With Ben viewed, his rows are the device's; the import diffs the save's host against the host's rows. */
    @Test
    fun testThePreviewReadsTheHostEvenWithAFarmhandActive() =
        blocking {
            val farmId = farm()
            players(farmId)
            assertTrue(coop.setViewedPlayer(farmId, BEN))
            val viewed = coop.viewedPlayerId(farmId)
            assertEquals(BEN, viewed)
            val fishDomain = SaveImportKeys.flagDomain(ImportCategory.FISH)!!
            store.setCompleted(farmId, fishDomain, fish("(O)145"), true, viewed) // the viewed (Ben's) rows
            store.setValue(farmId, TrackerDomains.FRIENDSHIP_HEARTS, mapping.villagers.getValue("Abigail"), 6, viewed)
            store.setCompleted(farmId, fishDomain, fish("(O)143"), true, ProgressScope.HOST) // the host's own
            val farm = reader.currentState(farmId)!!
            assertEquals("the host's fish, not the active farmhand's", setOf(fish("(O)143")), farm.fish.done)
            assertNull("the host's hearts, not the active farmhand's", farm.friendship.hearts[mapping.villagers.getValue("Abigail")])
        }

    @Test
    fun testKnownPlayersAreTheFarmhandsWithAnIdAndTheRemovedOnes() =
        blocking {
            val farmId = farm()
            players(farmId)
            store.setCompleted(farmId, SaveImportKeys.flagDomain(ImportCategory.FISH)!!, fish("(O)145"), true, BEN)
            // Removed: a derived id, and a hand-added row whose text names an id.
            removed(farmId, "farmhand-333", PlayerRecord("", "Old"))
            removed(farmId, "p-x", PlayerRecord("", "X", false, "444"))
            val known = reader.knownCoopPlayers(farmId, setOf("111", "333", "444", "999"))
            assertEquals("Cleo has no save id; the host is never a farmhand match", setOf("111"), known.players.keys)
            assertEquals("Benny", known.players["111"]?.name)
            assertEquals("read through Ben's own rows", setOf(fish("(O)145")), known.players["111"]?.state?.fish?.done)
            assertEquals(setOf("333", "444"), known.removed)
            // Gate B1: only the ids the save names are read; Ben costs nothing when the save does not name him.
            assertEquals(KnownCoopPlayers(), reader.knownCoopPlayers(farmId, setOf("999")))
            assertEquals(KnownCoopPlayers(), reader.knownCoopPlayers(farmId, emptySet()))
        }

    /**
     * The farmhands go through the one apply for the current farm and through "Create New Farm from Save": each farm
     * gets Ben's roster row and records the host's id once; every write is the apply's own set (no check-off).
     */
    @Test
    fun testTheFarmhandsGoThroughTheOneApplyAndCreateFarm() =
        blocking {
            val farmId = farm()
            val ben = FarmhandImport("Ben", "111", FarmhandImport.Status.New, FarmImportDiff())
            val hooks = CountingHooks()
            store.importHooks = hooks
            SaveImportApplier(store, guideData).apply(FarmImportDiff(), setOf(ImportCategory.FISH), farmId, "-571", listOf(ben))
            val header =
                SaveHeader(
                    gameVersion = "1.6.15", farmerName = "Mira", farmName = "Willow", day = 1, season = SaveSeason.SPRING,
                    year = 1, farmType = SaveFarmType.STANDARD, money = 0, totalMoneyEarned = 0, uniqueMultiplayerId = "-571",
                    warnings = emptyList(),
                )
            val created = SaveImportFarmCreator(store, guideData).createFarm(header, FarmImportDiff(), emptySet(), listOf(ben))
            val expected = PlayerRecord(PlayerRecord.farmhandId("111"), "Ben", false, "111")
            for (id in listOf(farmId, created)) {
                assertEquals(listOf(PlayerRecord.host(id), expected), coop.players(id).first())
                assertEquals("the host's id, once each", "-571", SaveImportRecord(store).uniqueMultiplayerId(id))
            }
            assertEquals("the context, Ben's row, a player count of 2 and the record, per apply", 2 * 5, hooks.writes)
            assertEquals(2, store.farms().first().single { it.id == created }.context.playerCount)
        }

    /**
     * The import's per-player categories and [ProgressScope] agree: every domain a farmhand's categories write is a
     * per-player domain, so it lands on the farmhand's rows; the shared categories are never per-player. Then a farmhand
     * diff with a key in every per-player category is applied, and every row lands under the farmhand's id.
     */
    @Test
    fun testEveryPerPlayerImportCategoryWritesPerPlayerDomains() =
        blocking {
            val domains =
                mapOf(
                    ImportCategory.FISH to listOf(TrackerDomains.FISH),
                    ImportCategory.COOKING to listOf(TrackerDomains.COOKED_DISHES),
                    ImportCategory.FRIENDSHIP to
                        listOf(TrackerDomains.FRIENDSHIP_HEARTS, TrackerDomains.FRIENDSHIP_DATING, TrackerDomains.SPOUSE),
                    ImportCategory.CRAFTING to
                        listOf(com.pickledgames.stardewvalleyguide.crafting.CraftingProgress.CRAFTING, com.pickledgames.stardewvalleyguide.crafting.CraftingProgress.CRAFTING_LEARNED),
                    ImportCategory.SHIPPED to listOf(SaveImportKeys.flagDomain(ImportCategory.SHIPPED)!!),
                    ImportCategory.SECRET_NOTES to listOf(SaveImportKeys.flagDomain(ImportCategory.SECRET_NOTES)!!),
                    ImportCategory.MONSTERS to listOf(SaveImportKeys.KILLS_DOMAIN),
                    ImportCategory.MASTERY to listOf(SaveImportKeys.flagDomain(ImportCategory.MASTERY)!!),
                )
            assertEquals(ImportCategory.perPlayer, domains.keys)
            for ((category, ids) in domains) {
                for (id in ids) assertEquals("$category: $id", ProgressScope.PER_PLAYER, ProgressScope.of(id))
            }
            assertTrue(
                ImportCategory.perPlayer.intersect(
                    setOf(ImportCategory.DATE, ImportCategory.FARM_TYPE, ImportCategory.MUSEUM, ImportCategory.COMMUNITY_CENTER),
                ).isEmpty(),
            )
            assertEquals(domains.values.flatten().toSet(), SaveImportFarmState.PER_PLAYER_DOMAINS.toSet())

            // Every per-player category, applied for Ben: every row is his, in its category's domains.
            val farmId = farm()
            val empty = SaveImportMappingBuilder.emptyFarm(guideData)
            val villager = empty.friendship.known.keys.first { it !in mapping.roommates }
            val goal = empty.monsters.known.keys.first { !it.startsWith("claimed.") }
            val learned = empty.crafting.known.keys.first { CraftingImportKey.decode(it)?.crafted == false }
            val crafted = empty.crafting.known.keys.first { CraftingImportKey.decode(it)?.crafted == true }
            val dish = empty.cooking.known.keys.first { SaveImportKeys.dishLegacyKey(it) != null }
            val diff =
                FarmImportDiff(
                    mapOf(
                        ImportCategory.FISH to CategoryDiff(toComplete = setOf(empty.fish.known.keys.first())),
                        ImportCategory.COOKING to CategoryDiff(toComplete = setOf(dish)),
                        ImportCategory.FRIENDSHIP to
                            CategoryDiff(
                                toComplete = setOf(villager),
                                changed = listOf(FarmImportChange.Spouse(null, villager), FarmImportChange.Hearts(villager, null, 12)),
                            ),
                        ImportCategory.CRAFTING to CategoryDiff(toComplete = setOf(learned, crafted)),
                        ImportCategory.SHIPPED to CategoryDiff(toComplete = setOf(empty.shipped.known.keys.first())),
                        ImportCategory.SECRET_NOTES to CategoryDiff(toComplete = setOf(empty.secretNotes.known.keys.first())),
                        ImportCategory.MONSTERS to CategoryDiff(changed = listOf(FarmImportChange.Kills(goal, 0, 7))),
                        ImportCategory.MASTERY to CategoryDiff(toComplete = setOf(empty.mastery.known.keys.first())),
                    ),
                )
            val ben = FarmhandImport("Ben", "111", FarmhandImport.Status.New, diff)
            SaveImportApplier(store, guideData).apply(FarmImportDiff(), emptySet(), farmId, "-1", listOf(ben))
            val rows = db.getTrackerProgressDao().allRows(farmId)
            val benRows = rows.filter { it.playerId == BEN }
            assertEquals("a row in every per-player domain", domains.values.flatten().toSet(), benRows.map { it.domain }.toSet())
            assertEquals(
                "the host has only Ben's roster row and the record",
                setOf(CoopRoster.DOMAIN, SaveImportRecord.DOMAIN),
                rows.filter { it.playerId == ProgressScope.HOST }.map { it.domain }.toSet(),
            )
            assertEquals("Ben's hearts within his own spouse's cap", 12, benRows.single { it.domain == TrackerDomains.FRIENDSHIP_HEARTS }.intValue)
        }

    private class CountingHooks : ImportHooks {
        var writes = 0

        override fun beforeWrite(index: Int) {
            writes++
        }
    }

    companion object {
        private const val TIMEOUT_MS = 60_000L
        private const val BEN = "farmhand-111"
    }
}
