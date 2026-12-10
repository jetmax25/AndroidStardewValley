package com.pickledgames.stardewvalleyguide.saveimport

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.TrackerProgressEntry
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayerCount
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmSettingsModel
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ImportHooks
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-480: importing a co-op save on Room. Ports iOS `CoopSaveImportTests` at `034ccf35`
 * (`StardewValleyGuide/StardewValleyGuideTests/CoopSaveImportTests.swift`) by name, over ASV-482's [CoopSaveFixture]
 * (pc16 with Ben, Ana and a blank cabin). The save's `<player>` is the host; each farmhand becomes, or is matched by
 * `UniqueMultiplayerID` to, a co-op player whose per-player progress is written to their own rows, in the import's one
 * transaction. Shared progress comes from the host only. `testTwoDevicesImportingTheSameSaveConverge` is not ported:
 * Android has no sync (D5).
 *
 * The import is the screen's flow as iOS's `importSave` drives it: the host diffed against ASV-493's
 * [SaveImportFarmState.currentState], each farmhand against [SaveImportFarmState.knownCoopPlayers] through
 * [FarmhandImport.make], then [SaveImportApplier.apply] with every category and every farmhand that writes.
 *
 * In-memory Room through [RoomTestDb] (A15); every wait is bounded ([withTimeout], a latch's timeout); the race's
 * second thread is joined or cancelled with `cancelAndJoin` before the test ends. No sleeps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CoopSaveImportTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences =
        context.getSharedPreferences("coop-save-import-test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val reader = SaveImportFarmState(store, guideData)
    private val applier = SaveImportApplier(store, guideData)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())

    @After
    fun clear() {
        store.importHooks = null
        preferences.edit().clear().commit()
    }

    private fun <T> blocking(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT_MS) { block() } }

    // Helpers (iOS's `bed`, `save`, `diffs`, `importSave`)

    private val mapping: SaveImportMapping by lazy { blocking { SaveImportMappingBuilder.mapping(guideData) } }
    private val empty: CurrentFarmState by lazy { blocking { SaveImportMappingBuilder.emptyFarm(guideData) } }

    /** The app's first farm, as at launch. */
    private suspend fun farm(): Long {
        store.ensureFirstFarm()
        return store.currentFarm().first()!!.id
    }

    private fun save(farmhands: String = CoopSaveFixture.ben + CoopSaveFixture.ana + CoopSaveFixture.blankCabin): SaveSnapshot {
        val bytes = CoopSaveFixture.farmXml(farmhands).toByteArray(Charsets.UTF_8)
        return SaveFolderReader.snapshot(openFarm = { ByteArrayInputStream(bytes) }, openSaveGameInfo = null)
    }

    private suspend fun diffs(
        farmId: Long,
        incoming: SaveSnapshot,
    ): Pair<FarmImportDiff, List<FarmhandImport>> {
        val host = FarmImportDiff.make(reader.currentState(farmId)!!, incoming, mapping)
        val known = reader.knownCoopPlayers(farmId, incoming.farmhands.map { it.uniqueMultiplayerId }.toSet())
        return host to FarmhandImport.make(incoming.farmhands, known, empty, mapping)
    }

    private suspend fun importSave(
        farmId: Long,
        incoming: SaveSnapshot,
        applier: SaveImportApplier = this.applier,
    ) {
        val (host, farmhands) = diffs(farmId, incoming)
        applier.apply(host, ALL, farmId, incoming.header.uniqueMultiplayerId, farmhands.filter { it.writes })
    }

    private val benId = PlayerRecord.farmhandId(CoopSaveFixture.BEN_ID)
    private val anaId = PlayerRecord.farmhandId(CoopSaveFixture.ANA_ID)

    private suspend fun players(farmId: Long): List<PlayerRecord> = coop.players(farmId).first()

    private suspend fun playerCount(farmId: Long): Int = store.farms().first().single { it.id == farmId }.context.playerCount

    private fun villager(name: String): String = mapping.villagers.getValue(name)

    private fun fish(id: String): String = mapping.fish.getValue(id)

    /** Player [playerId]'s per-player state as the import reads it ([ProgressScope.HOST] for the host). */
    private suspend fun state(
        farmId: Long,
        playerId: String,
    ): CurrentFarmState = reader.playerState(farmId, playerId)

    private suspend fun hearts(
        farmId: Long,
        playerId: String,
        villager: String,
    ): Int? = store.slots(farmId, TrackerDomains.FRIENDSHIP_HEARTS, villager(villager), playerId).intValue

    private fun rows(farmId: Long): List<TrackerProgressEntry> = db.getTrackerProgressDao().allRows(farmId)

    private fun farmhandRows(farmId: Long): List<TrackerProgressEntry> = rows(farmId).filter { it.playerId != ProgressScope.HOST }

    // G1: three players with their own data

    @Test
    fun testImportingTheCoopSaveCreatesTwoFarmhandsWithTheirOwnProgress() =
        blocking {
            val farmId = farm()
            val incoming = save()
            assertEquals(listOf("Ben", "Ana"), incoming.farmhands.map { it.name })
            assertEquals(1, incoming.skippedFarmhands.size)

            importSave(farmId, incoming)

            assertEquals(
                "3 players; the empty cabin is no one",
                listOf(
                    PlayerRecord.host(farmId),
                    PlayerRecord(benId, "Ben", false, CoopSaveFixture.BEN_ID),
                    PlayerRecord(anaId, "Ana", false, CoopSaveFixture.ANA_ID),
                ),
                players(farmId),
            )
            val host = state(farmId, ProgressScope.HOST).fish.done
            val ben = state(farmId, benId).fish.done
            val ana = state(farmId, anaId).fish.done
            assertTrue("pc16's host fish", fish("(O)145") in host)
            assertFalse(fish("(O)132") in host)
            assertTrue(fish("(O)132") in ben)
            assertFalse(fish("(O)145") in ben)
            assertTrue(fish("(O)136") in ana)
            assertFalse(fish("(O)132") in ana)
            assertEquals("pc16's host: 2499 points", 9, hearts(farmId, ProgressScope.HOST, "Sam"))
            assertEquals("1000 points / 250", 4, hearts(farmId, benId, "Abigail"))
            assertNull(hearts(farmId, benId, "Sam"))
            assertEquals("500 points / 250", 2, hearts(farmId, anaId, "Sam"))
            assertTrue("pc16's host has Abigail at 0 points, not Ben's 4", (hearts(farmId, ProgressScope.HOST, "Abigail") ?: 0) == 0)

            // Shared progress is the host's only: no farmhand row outside the per-player domains.
            val farmhandRows = farmhandRows(farmId)
            assertTrue(farmhandRows.isNotEmpty())
            assertTrue(
                farmhandRows.map { it.domain }.toSet().toString(),
                farmhandRows.all { it.domain in SaveImportFarmState.PER_PLAYER_DOMAINS },
            )
            assertEquals(setOf(benId, anaId), farmhandRows.map { it.playerId }.toSet())
            assertEquals(
                "the farm records the host's id",
                incoming.header.uniqueMultiplayerId,
                SaveImportRecord(store).uniqueMultiplayerId(farmId),
            )
        }

    // G2: identity

    @Test
    fun testReimportMapsFarmhandsToTheSamePlayers() =
        blocking {
            val farmId = farm()
            importSave(farmId, save())
            val first = players(farmId)
            val count = rows(farmId).size
            importSave(farmId, save())
            assertEquals("player count unchanged on the second import", first, players(farmId))
            assertEquals("no row added", count, rows(farmId).size)

            // A farmhand the user renamed in the app is still matched by id, and keeps the app's name.
            coop.renamePlayer(farmId, benId, "Benjamin")
            val cleo = CoopSaveFixture.farmer(name = "Cleo", id = "444444", fish = "(O)145", friend = "Sam", points = 250)
            val three = save(CoopSaveFixture.ben + CoopSaveFixture.ana + cleo)
            val (_, farmhands) = diffs(farmId, three)
            assertEquals(
                listOf(FarmhandImport.Status.Existing("Benjamin"), FarmhandImport.Status.Existing("Ana"), FarmhandImport.Status.New),
                farmhands.map { it.status },
            )
            importSave(farmId, three)
            assertEquals("an unknown id creates one player", listOf("", "Benjamin", "Ana", "Cleo"), players(farmId).map { it.name })
        }

    // SVG-542: the player count after an import, a hand-added twin

    /** The import adds roster rows itself, so it applies the co-op `playerCount` rule in its one transaction. */
    @Test
    fun testAnImportedCoopFarmCountsItsPlayers() =
        blocking {
            val farmId = farm()
            assertEquals(1, playerCount(farmId))
            importSave(farmId, save())
            assertEquals("host + Ben + Ana; the empty cabin is no one", 3, playerCount(farmId))
            assertFalse("no stepper on the imported co-op farm", CoopPlayerCount.showsStepper(players(farmId).size))
            importSave(farmId, save())
            assertEquals(3, playerCount(farmId))
        }

    /** A single-player save leaves the farm's own player count alone. */
    @Test
    fun testASinglePlayerImportKeepsThePlayerCount() =
        blocking {
            val farmId = farm()
            store.updateContext(farmId) { it.copy(playerCount = 4) }
            importSave(farmId, save(farmhands = ""))
            assertEquals(1, players(farmId).size)
            assertEquals(4, playerCount(farmId))
        }

    /** More players than the game's limit (8 in 1.6): the roster keeps them all, `playerCount` reads 8. */
    @Test
    fun testAnImportPastTheGamesLimitReadsEight() =
        blocking {
            val farmId = farm()
            val nine =
                (1..9).joinToString("") {
                    CoopSaveFixture.farmer(name = "P$it", id = "80$it", fish = "(O)132", friend = "Abigail", points = 250)
                }
            importSave(farmId, save(farmhands = nine))
            assertEquals(10, players(farmId).size)
            assertEquals(8, playerCount(farmId))
        }

    /** A warning, not a merge: "Ben" added by hand (no save id) and the save's Ben are two players after the import. */
    @Test
    fun testAHandAddedTwinOfAnImportedPlayerIsWarnedAbout() =
        blocking {
            val farmId = farm()
            coop.addPlayer(farmId, "Ben")
            importSave(farmId, save())
            assertEquals("the import cannot match him", listOf("", "Ana", "Ben", "Ben"), players(farmId).map { it.name }.sorted())
            val warning = FarmSettingsModel.duplicateWarning(players(farmId))
            assertNotNull(warning)
            assertTrue(warning, warning!!.startsWith("Ben is listed twice"))
            assertEquals(4, playerCount(farmId))
        }

    @Test
    fun testAFarmhandAddedByHandIsMatchedByItsRecordedID() =
        blocking {
            val farmId = farm()
            coop.addPlayer(farmId, PlayerRecord("p-ben", "Ben", false, CoopSaveFixture.BEN_ID))
            importSave(farmId, save())
            assertEquals("Ben is not added a second time", listOf(PlayerRecord.hostId(farmId), anaId, "p-ben"), players(farmId).map { it.id })
            assertTrue("written to the matched player", fish("(O)132") in state(farmId, "p-ben").fish.done)
        }

    @Test
    fun testARemovedFarmhandIsNotReimported() =
        blocking {
            val farmId = farm()
            importSave(farmId, save())
            coop.removePlayer(farmId, benId)
            val (_, farmhands) = diffs(farmId, save())
            assertEquals(listOf(FarmhandImport.Status.Removed, FarmhandImport.Status.Existing("Ana")), farmhands.map { it.status })
            importSave(farmId, save())
            // Even handed straight to the applier, a removed id is never re-created (ids are never reused).
            val forced =
                FarmhandImport(
                    "Ben", CoopSaveFixture.BEN_ID, FarmhandImport.Status.New,
                    FarmImportDiff(mapOf(ImportCategory.FISH to CategoryDiff(toComplete = setOf(fish("(O)142"))))),
                )
            applier.apply(FarmImportDiff(), emptySet(), farmId, "-1", listOf(forced))
            assertEquals(listOf(PlayerRecord.hostId(farmId), anaId), players(farmId).map { it.id })
            assertTrue("still removed", store.slots(farmId, CoopRoster.DOMAIN, benId).completed)
            assertEquals(0, rows(farmId).count { it.playerId == benId })
        }

    /**
     * A removed hand-added player whose row recorded the save's id (`p-ben`, `111111`) blocks that id too: the applier
     * never creates `farmhand-111111` for it, even handed a new Ben (iOS `player(for:)`: a removed row naming the same
     * `UniqueMultiplayerID`). The derived id is not tombstoned here, so only that check stops it.
     */
    @Test
    fun aRemovedPlayerRecordingTheSavesIdIsNotReimported() =
        blocking {
            val farmId = farm()
            coop.addPlayer(farmId, PlayerRecord("p-ben", "Ben", false, CoopSaveFixture.BEN_ID))
            coop.removePlayer(farmId, "p-ben")
            assertEquals(setOf(CoopSaveFixture.BEN_ID), reader.knownCoopPlayers(farmId, setOf(CoopSaveFixture.BEN_ID)).removed)
            val forced =
                FarmhandImport(
                    "Ben", CoopSaveFixture.BEN_ID, FarmhandImport.Status.New,
                    FarmImportDiff(mapOf(ImportCategory.FISH to CategoryDiff(toComplete = setOf(fish("(O)132"))))),
                )
            applier.apply(FarmImportDiff(), emptySet(), farmId, "-1", listOf(forced))
            assertEquals(listOf(PlayerRecord.hostId(farmId)), players(farmId).map { it.id })
            assertEquals(0, rows(farmId).count { it.playerId == benId || it.entityId == benId })
        }

    /**
     * All or nothing: the apply throws after the farmhand rows (at [SaveImportApplier.RECORD_CHECKPOINT], inside the
     * transaction), and no farmhand, roster row or farmhand progress is kept. Without the one transaction (the farmhands
     * written in a transaction of their own before the host's) the roster rows and their progress stay: the close-out's
     * mutation 11.
     */
    @Test
    fun testAFailingSaveKeepsNoFarmhand() =
        blocking {
            val farmId = farm()
            val (host, farmhands) = diffs(farmId, save())
            var farmhandRowsAtThrow = 0
            store.importHooks =
                object : ImportHooks {
                    override fun checkpoint(point: String) {
                        if (point != SaveImportApplier.RECORD_CHECKPOINT) return
                        // On the transaction's thread: the farmhands are written, not yet committed.
                        farmhandRowsAtThrow = db.getTrackerProgressDao().rowsOfDomainNow(farmId, CoopRoster.DOMAIN).size
                        throw Refused()
                    }
                }
            try {
                applier.apply(host, ALL, farmId, "-1", farmhands)
                fail("the apply should throw")
            } catch (_: Refused) {
            }
            store.importHooks = null
            assertEquals("the throw came after both farmhand rows", 2, farmhandRowsAtThrow)
            assertEquals(listOf(PlayerRecord.hostId(farmId)), players(farmId).map { it.id })
            assertEquals(0, farmhandRows(farmId).size)
            assertEquals(0, rows(farmId).count { it.domain == CoopRoster.DOMAIN })
            assertEquals(1, playerCount(farmId))
        }

    // R43 / R49: never a check-off

    /**
     * The import, then the re-import (matched players), writes only the apply's own sets (counted by [ImportHooks]);
     * Android has no check-off hook to count (ASV-485's decision), so "no check-off" is that every write is the apply's
     * and a re-import of the same save writes no tracker row for any player beyond the record.
     */
    @Test
    fun testACoopImportFiresNoCheckOffForAnyPlayer() =
        blocking {
            val farmId = farm()
            importSave(farmId, save())
            val before = rows(farmId).filter { it.domain != SaveImportRecord.DOMAIN }.map { listOf(it.domain, it.entityId, it.playerId, it.completed, it.intValue, it.textValue) }
            var writes = 0
            store.importHooks = object : ImportHooks {
                override fun beforeWrite(index: Int) {
                    writes++
                }
            }
            importSave(farmId, save())
            assertEquals("the import wrote", 3, players(farmId).size)
            assertEquals("the re-import: the context and the record only", 3, writes)
            assertEquals(before, rows(farmId).filter { it.domain != SaveImportRecord.DOMAIN }.map { listOf(it.domain, it.entityId, it.playerId, it.completed, it.intValue, it.textValue) })
        }

    // 541 gate N2: the host's state, whoever is active

    @Test
    fun testThePreviewDiffsTheHostEvenWithAFarmhandActive() =
        blocking {
            val farmId = farm()
            val incoming = save()
            importSave(farmId, incoming)
            assertTrue(coop.setViewedPlayer(farmId, benId))
            assertEquals("the device views Ben", benId, coop.viewedPlayerId(farmId))
            val state = reader.currentState(farmId)!!
            assertTrue(fish("(O)145") in state.fish.done)
            assertFalse("the host's fish, not the active farmhand's", fish("(O)132") in state.fish.done)
            val (host, farmhands) = diffs(farmId, incoming)
            assertTrue("the host is up to date: ${host.categories.filterValues { !it.isEmpty }}", host.isEmpty)
            assertFalse("both farmhands are up to date", farmhands.any { it.writes })
        }

    // R52: bounded and quick

    /**
     * The reads after the parse (the host's state and the co-op players the save names), on a single-player farm and
     * on a farm with 8 imported farmhands. Runs on the in-memory Room of [RoomTestDb], not a file-backed store as iOS's
     * `bed(fileBacked: true)` does; Android's store is Room on its own thread (no main actor); the bounds are iOS's shape
     * with Robolectric's headroom (see the close-out). The name is iOS's.
     */
    @Test
    fun testTheMainActorReadsAfterTheParseStayQuickOnAFileStore() =
        blocking {
            suspend fun reads(
                farmId: Long,
                incoming: SaveSnapshot,
            ): Long {
                val start = System.nanoTime()
                reader.currentState(farmId)
                val ids = incoming.farmhands.map { it.uniqueMultiplayerId }.toSet()
                if (ids.isNotEmpty()) reader.knownCoopPlayers(farmId, ids)
                return (System.nanoTime() - start) / 1_000_000
            }
            val single = farm()
            val solo = save(farmhands = "")
            importSave(single, solo)
            val soloMs = reads(single, solo)

            val coopFarm = store.createFarm("Co-op", com.pickledgames.stardewvalleyguide.enums.FarmType.Standard)
            val eight = save(farmhands = eightFarmhands())
            importSave(coopFarm, eight)
            assertEquals(9, players(coopFarm).size)
            val coopMs = reads(coopFarm, eight)
            println("ASV-480 reads after the parse: single $soloMs ms, 8 farmhands $coopMs ms")
            assertTrue("single-player farm: $soloMs ms", soloMs < SINGLE_BOUND_MS)
            assertTrue("8 farmhands: $coopMs ms", coopMs < COOP_BOUND_MS)
        }

    /** At 8 farmhands (the game's default player limit) the import and the known players' states stay quick. */
    @Test
    fun testKnownPlayerStatesAndTheApplyStayQuickAtEightFarmhands() =
        blocking {
            val farmId = farm()
            val start = System.nanoTime()
            importSave(farmId, save(farmhands = eightFarmhands()))
            val known = reader.knownCoopPlayers(farmId, (1..8).map { "90$it" }.toSet())
            val elapsedMs = (System.nanoTime() - start) / 1_000_000
            assertEquals(8, known.players.size)
            assertEquals(9, players(farmId).size)
            assertTrue("import + known players at 8 farmhands took $elapsedMs ms", elapsedMs < 10_000)
        }

    private fun eightFarmhands(): String =
        (1..8).joinToString("") {
            CoopSaveFixture.farmer(name = "P$it", id = "90$it", fish = "(O)132", friend = "Abigail", points = 250 * it)
        }

    // Android only

    /** Save is truth for a farmhand as for the host: what Ben's save no longer has is undone on his rows only. */
    @Test
    fun aFarmhandsSaveThatNoLongerHasItUndoesIt() =
        blocking {
            val farmId = farm()
            importSave(farmId, save())
            assertTrue(fish("(O)132") in state(farmId, benId).fish.done)
            assertEquals(4, hearts(farmId, benId, "Abigail"))
            val changedBen = CoopSaveFixture.farmer(name = "Ben", id = CoopSaveFixture.BEN_ID, fish = "(O)142", friend = "Sam", points = 750)
            importSave(farmId, save(farmhands = changedBen + CoopSaveFixture.ana))
            val ben = state(farmId, benId)
            assertFalse("Bream undone", fish("(O)132") in ben.fish.done)
            assertTrue(fish("(O)142") in ben.fish.done)
            assertNull("Abigail's hearts cleared", hearts(farmId, benId, "Abigail"))
            assertEquals(3, hearts(farmId, benId, "Sam"))
            assertTrue("Ana untouched", fish("(O)136") in state(farmId, anaId).fish.done)
            assertEquals(2, hearts(farmId, anaId, "Sam"))
            val (_, again) = diffs(farmId, save(farmhands = changedBen + CoopSaveFixture.ana))
            assertFalse("a re-diff is empty", again.any { it.writes })
        }

    /**
     * Each farmhand's hearts are capped by their own spouse, read back inside the transaction: the host married to
     * Abigail never lifts Ben's cap to 14, and Ana married to Sam gets her 14.
     */
    @Test
    fun aFarmhandsHeartsAreCappedByTheirOwnSpouse() =
        blocking {
            val farmId = farm()
            val abigail = villager("Abigail")
            val sam = villager("Sam")
            val hostDiff =
                FarmImportDiff(
                    mapOf(
                        ImportCategory.FRIENDSHIP to
                            CategoryDiff(changed = listOf(FarmImportChange.Spouse(null, abigail), FarmImportChange.Hearts(abigail, null, 14))),
                    ),
                )
            val ben =
                FarmhandImport(
                    "Ben", CoopSaveFixture.BEN_ID, FarmhandImport.Status.New,
                    FarmImportDiff(mapOf(ImportCategory.FRIENDSHIP to CategoryDiff(changed = listOf(FarmImportChange.Hearts(abigail, null, 14))))),
                )
            val ana =
                FarmhandImport(
                    "Ana", CoopSaveFixture.ANA_ID, FarmhandImport.Status.New,
                    FarmImportDiff(
                        mapOf(
                            ImportCategory.FRIENDSHIP to
                                CategoryDiff(changed = listOf(FarmImportChange.Spouse(null, sam), FarmImportChange.Hearts(sam, null, 14))),
                        ),
                    ),
                )
            applier.apply(hostDiff, setOf(ImportCategory.FRIENDSHIP), farmId, "-1", listOf(ben, ana))
            assertEquals("the host's spouse", 14, hearts(farmId, ProgressScope.HOST, "Abigail"))
            assertEquals("Ben is not married to Abigail: capped at 10", 10, hearts(farmId, benId, "Abigail"))
            assertEquals("Ana's own spouse", 14, hearts(farmId, anaId, "Sam"))
            assertEquals(sam, state(farmId, anaId).friendship.spouse)
            assertNull(state(farmId, benId).friendship.spouse)
            assertEquals(abigail, state(farmId, ProgressScope.HOST).friendship.spouse)
        }

    /** A farmhand's shared categories (date, farm type, museum, Community Center) are never written: the host's only. */
    @Test
    fun aFarmhandsSharedCategoriesAreNeverWritten() =
        blocking {
            val farmId = farm()
            val ccKey = empty.communityCenter.known.keys.first()
            val museumKey = empty.museum.known.keys.first()
            val ben =
                FarmhandImport(
                    "Ben", CoopSaveFixture.BEN_ID, FarmhandImport.Status.New,
                    FarmImportDiff(
                        mapOf(
                            ImportCategory.COMMUNITY_CENTER to CategoryDiff(toComplete = setOf(ccKey)),
                            ImportCategory.MUSEUM to CategoryDiff(toComplete = setOf(museumKey)),
                            ImportCategory.FISH to CategoryDiff(toComplete = setOf(fish("(O)132"))),
                        ),
                    ),
                )
            applier.apply(FarmImportDiff(), emptySet(), farmId, "-1", listOf(ben))
            val host = reader.currentState(farmId)!!
            assertTrue("no Community Center key", host.communityCenter.done.isEmpty())
            assertTrue("no museum key", host.museum.done.isEmpty())
            assertTrue(fish("(O)132") in state(farmId, benId).fish.done)
            assertEquals(
                "only Ben's fish, his roster row and the record",
                setOf(SaveImportKeys.flagDomain(ImportCategory.FISH)!!, CoopRoster.DOMAIN, SaveImportRecord.DOMAIN),
                rows(farmId).map { it.domain }.toSet(),
            )
        }

    /** [CoopRoster.checkAdd] runs on the roster read inside the transaction: a full roster (64 farmhands) adds no 65th. */
    @Test
    fun aFullRosterAddsNoFarmhand() =
        blocking {
            val farmId = farm()
            for (i in 1..CoopRoster.ROW_LIMIT) {
                store.setText(farmId, CoopRoster.DOMAIN, "player-$i", CoopRoster.encode(PlayerRecord("player-$i", "P$i")))
            }
            val ben =
                FarmhandImport(
                    "Ben", CoopSaveFixture.BEN_ID, FarmhandImport.Status.New,
                    FarmImportDiff(mapOf(ImportCategory.FISH to CategoryDiff(toComplete = setOf(fish("(O)132"))))),
                )
            applier.apply(FarmImportDiff(), emptySet(), farmId, "-1", listOf(ben))
            assertFalse("refused: the roster is full", players(farmId).any { it.id == benId })
            assertEquals(0, rows(farmId).count { it.playerId == benId || it.entityId == benId })
        }

    /** At most [SaveSnapshot.FARMHAND_LIMIT] farmhands are read (iOS `prefix`, before the removed ones are skipped). */
    @Test
    fun farmhandsPastTheLimitAreNotWritten() =
        blocking {
            val farmId = farm()
            val removed = (1..SaveSnapshot.FARMHAND_LIMIT).map { FarmhandImport("R$it", "7$it", FarmhandImport.Status.Removed, FarmImportDiff()) }
            val ben = FarmhandImport("Ben", CoopSaveFixture.BEN_ID, FarmhandImport.Status.New, FarmImportDiff())
            applier.apply(FarmImportDiff(), emptySet(), farmId, "-1", removed + ben)
            assertEquals("the 65th farmhand is past the bound", listOf(PlayerRecord.hostId(farmId)), players(farmId).map { it.id })
        }

    /** The record stays the apply's last two writes with farmhands: they are written before [SaveImportApplier.RECORD_CHECKPOINT]. */
    @Test
    fun aCoopApplysRecordIsItsLastTwoWrites() =
        blocking {
            val farmId = farm()
            val (host, farmhands) = diffs(farmId, save())
            var atRecord = -1
            var writes = 0
            store.importHooks =
                object : ImportHooks {
                    override fun checkpoint(point: String) {
                        if (point == SaveImportApplier.RECORD_CHECKPOINT) atRecord = writes
                    }

                    override fun beforeWrite(index: Int) {
                        writes++
                    }
                }
            applier.apply(host, ALL, farmId, "-1", farmhands)
            store.importHooks = null
            assertEquals(3, players(farmId).size)
            assertEquals("only the record's two rows after the checkpoint", 2, writes - atRecord)
        }

    /**
     * Two live farmhands recording the same `UniqueMultiplayerID` (`farmhand-111111` and a hand-added `p-ben`):
     * [SaveImportFarmState.knownCoopPlayers] keeps the first by roster order, `farmhand-111111` (iOS keeps the last;
     * Decisions), and the applier writes Ben's save to that same player, so the preview and the write agree.
     */
    @Test
    fun twoPlayersRecordingOneIdAreMatchedToTheFirstByTheKnownPlayersAndTheApplier() =
        blocking {
            val farmId = farm()
            val roster =
                mapOf(
                    benId to TrackerSlots(textValue = CoopRoster.encode(PlayerRecord(benId, "Ben", false, CoopSaveFixture.BEN_ID))),
                    "p-ben" to TrackerSlots(textValue = CoopRoster.encode(PlayerRecord("p-ben", "Benny", false, CoopSaveFixture.BEN_ID))),
                )
            val pure = SaveImportFarmState.knownCoopPlayers(farmId, roster, setOf(CoopSaveFixture.BEN_ID))
            assertEquals(benId, pure.players.getValue(CoopSaveFixture.BEN_ID).id)

            for ((id, slots) in roster) store.setText(farmId, CoopRoster.DOMAIN, id, slots.textValue)
            val known = reader.knownCoopPlayers(farmId, setOf(CoopSaveFixture.BEN_ID))
            assertEquals("Ben", known.players.getValue(CoopSaveFixture.BEN_ID).name)
            val ben =
                FarmhandImport(
                    "Ben", CoopSaveFixture.BEN_ID, FarmhandImport.Status.Existing("Ben"),
                    FarmImportDiff(mapOf(ImportCategory.FISH to CategoryDiff(toComplete = setOf(fish("(O)132"))))),
                )
            applier.apply(FarmImportDiff(), emptySet(), farmId, "-1", listOf(ben))
            assertTrue("written to the matched player", fish("(O)132") in state(farmId, benId).fish.done)
            assertEquals("never to the other", 0, rows(farmId).count { it.playerId == "p-ben" })
        }

    /**
     * Race (deterministic, ASV-480): a co-op re-import and S6a-405's roster add leave every player and their count. The
     * co-op save was imported (and re-imported once, nothing racing), so host, Ben and Ana are on the roster and
     * `playerCount` is 3. The re-import is held at
     * [SaveImportApplier.PLAYER_COUNT_CHECKPOINT], right after its roster read for the count, inside its transaction.
     * `addPlayer("Sam")` runs on a second real thread: a [CoopPlayers] over a [FarmStore] on the same database with
     * [Dispatchers.IO], never [RoomTestDb.io] (one thread, held by the apply). The test waits up to 2 s for the add, then
     * releases the apply. Sam's add cannot commit while the import's transaction is open, so it runs after the commit
     * and recounts: the roster holds the host, both farmhands and Sam once each, and `playerCount` is 4. Mutation: the
     * count read before the transaction opens, the hold between that read and the transaction: Sam's add completes in
     * the gap (4), then the apply writes its stale 3.
     */
    @Test
    fun aCoopApplyAndARosterAddLeaveEveryPlayerAndTheirCount() {
        val addScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val release = CountDownLatch(1)
        try {
            blocking {
                val farmId = farm()
                // Imported, then re-imported once with nothing racing, so the precondition (3 players, count 3) holds
                // under the mutation too and only the race below tells the two apart.
                importSave(farmId, save())
                importSave(farmId, save())
                assertEquals(3, playerCount(farmId))
                assertEquals(3, players(farmId).size)

                val held = CountDownLatch(1)
                store.importHooks =
                    object : ImportHooks {
                        override fun checkpoint(point: String) {
                            if (point != SaveImportApplier.PLAYER_COUNT_CHECKPOINT) return
                            held.countDown()
                            check(release.await(TIMEOUT_MS, TimeUnit.MILLISECONDS)) { "the race test never released the apply" }
                        }
                    }
                val (host, farmhands) = diffs(farmId, save())
                val apply = addScope.async { applier.apply(host, ALL, farmId, "-1", farmhands.filter { it.writes }) }
                assertTrue("the apply reached its count", held.await(TIMEOUT_MS, TimeUnit.MILLISECONDS))

                val ioStore = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.IO)
                val addCoop = CoopPlayers(ioStore, ActivePlayerPreference(preferences), addScope)
                val add = addScope.async { addCoop.addPlayer(farmId, "Sam") }
                val addedWhileHeld =
                    try {
                        withTimeoutOrNull(ADD_WAIT_MS) { add.await() } != null
                    } finally {
                        release.countDown() // never leave the apply (and Room's one thread) held
                    }
                apply.await()
                val sam = add.await()
                store.importHooks = null

                val roster = players(farmId)
                assertEquals(
                    "the host, both farmhands and Sam once each (the add ${if (addedWhileHeld) "finished" else "waited"} while held)",
                    listOf(PlayerRecord.hostId(farmId), benId, anaId, sam.id).sorted(),
                    roster.map { it.id }.sorted(),
                )
                assertEquals("whichever ran second counted both", 4, playerCount(farmId))
            }
        } finally {
            release.countDown() // a failure before the release must not leave the apply held
            runBlocking { addScope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin() }
            addScope.cancel()
        }
    }

    private class Refused : RuntimeException("refused")

    companion object {
        private const val TIMEOUT_MS = 60_000L
        private const val ADD_WAIT_MS = 2_000L
        private val ALL = ImportCategory.entries.toSet()

        /** Robolectric's headroom over iOS's 0.3 s and 2.6 s (measured values in the close-out). */
        private const val SINGLE_BOUND_MS = 3_000L
        private const val COOP_BOUND_MS = 6_000L
    }
}
