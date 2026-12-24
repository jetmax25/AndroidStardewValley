package com.pickledgames.stardewvalleyguide.l10n

import androidx.compose.ui.test.onNodeWithTag
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.saveimport.CategoryState
import com.pickledgames.stardewvalleyguide.saveimport.CategoryDiff
import com.pickledgames.stardewvalleyguide.saveimport.CoopSaveFixture
import com.pickledgames.stardewvalleyguide.saveimport.CraftingImportKey
import com.pickledgames.stardewvalleyguide.saveimport.CurrentFarmState
import com.pickledgames.stardewvalleyguide.saveimport.FarmImportDiff
import com.pickledgames.stardewvalleyguide.saveimport.FriendshipState
import com.pickledgames.stardewvalleyguide.saveimport.ImportCategory
import com.pickledgames.stardewvalleyguide.saveimport.KillsState
import com.pickledgames.stardewvalleyguide.saveimport.KnownCoopPlayers
import com.pickledgames.stardewvalleyguide.saveimport.MappedBundle
import com.pickledgames.stardewvalleyguide.saveimport.MappedSlot
import com.pickledgames.stardewvalleyguide.saveimport.SaveBundleDefinition
import com.pickledgames.stardewvalleyguide.saveimport.SaveBundleSlot
import com.pickledgames.stardewvalleyguide.saveimport.SaveFarmDate
import com.pickledgames.stardewvalleyguide.saveimport.SaveFarmType
import com.pickledgames.stardewvalleyguide.saveimport.SaveFarmhand
import com.pickledgames.stardewvalleyguide.saveimport.SaveFixtures
import com.pickledgames.stardewvalleyguide.saveimport.SaveFolderEntry
import com.pickledgames.stardewvalleyguide.saveimport.SaveFriendship
import com.pickledgames.stardewvalleyguide.saveimport.SaveFriendshipStatus
import com.pickledgames.stardewvalleyguide.saveimport.SaveHeader
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportCurrentFarm
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportDependencies
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportHelp
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportItem
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportKeys
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportMapping
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportMappingBuilder
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportModel
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportPreview
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportPhase
import com.pickledgames.stardewvalleyguide.saveimport.SaveImportRecord
import com.pickledgames.stardewvalleyguide.saveimport.SaveParseError
import com.pickledgames.stardewvalleyguide.saveimport.SaveParseWarning
import com.pickledgames.stardewvalleyguide.saveimport.SaveSeason
import com.pickledgames.stardewvalleyguide.saveimport.SaveSkippedFarmhand
import com.pickledgames.stardewvalleyguide.saveimport.SaveSnapshot
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportContent
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportScreen
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportTags
import com.pickledgames.stardewvalleyguide.ui.saveimport.saveImportDependencies
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-667: Import from Save in the other languages. Every phase of the screen and the help sheet is swept; the German
 * words are checked for counts and positions; a model kept over a language change shows none of the old words; and a
 * save imported in German stores what it stores in English.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h6000dp")
class SaveimportL10nTest {

    @get:Rule val reset = L10nReset()

    @get:Rule val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val sweep by lazy {
        L10nSweep(
            compose, "saveimport", "component",
            seeded = listOf(
                "Willow Farm", "Willow", "Mira", "Ben", "Ana", "Annie", "Cal", "Dee", "Nobody", "Twin", "Wood (Spring)",
                "Stone (Spring)", "Emerald", "Amphora", "Sunfish", "Fried Egg", "Penny", "Haley", "Abigail", "Chest",
                "Furnace", "Parsnip", "Note One", "Slimes", "Bats", "Farming Mastery", "Foraging Mastery", "Rare Crops",
                "River Jelly",
            ),
        )
    }

    // The screens

    @Test
    fun introAndHelp() {
        sweep.screen { Screen(remember { model(dependencies()) }) }
        sweep.screen(open = { click(SaveImportTags.HELP_BUTTON) }) { Screen(remember { model(dependencies()) }) }
    }

    @Test
    fun reading() = sweep.screen {
        StardewTheme(darkTheme = false) {
            SaveImportContent(
                model = remember { model(dependencies()) },
                onChoose = {},
                onHelp = {},
                listing = true,
            )
        }
    }

    @Test
    fun everyReadFailure() {
        val errors = listOf(
            SaveParseError.UnsupportedVersion("1.4"),
            SaveParseError.UnsupportedVersion(null),
            SaveParseError.NotASaveFolder,
            SaveParseError.MalformedXml(9),
            SaveParseError.TooLarge,
            IllegalStateException("x"),
        )
        for (error in errors) {
            reaches(SaveImportTags.MESSAGE) { picked(dependencies(read = { throw error })) }
        }
        reaches(SaveImportTags.MESSAGE) { model(dependencies()).also { it.handlePicked(Result.failure(Exception())) } }
        reaches(SaveImportTags.MESSAGE) { picked(dependencies(farmExists = false)) }
    }

    @Test
    fun previewWithEveryCategoryPlayerAndWarning() = sweep.screen(open = ::expandEverything) {
        Screen(remember { picked(dependencies()) })
    }

    @Test
    fun previewThatClearsAndRemoves() = sweep.screen(open = ::expandEverything) {
        Screen(remember { picked(dependencies(clearing = true)) })
    }

    @Test
    fun upToDate() =
        reaches(SaveImportTags.UP_TO_DATE) { picked(dependencies(read = { upToDateSnapshot() }, farm = upToDateFarm())) }

    @Test
    fun appliedCreatedAndRefused() {
        reaches(SaveImportTags.APPLIED) { picked(dependencies()).also { it.applyToCurrentFarm() } }
        reaches(SaveImportTags.APPLIED) { picked(dependencies()).also { it.createNewFarm() } }
        reaches(SaveImportTags.MESSAGE) { picked(dependencies(refuse = true)).also { it.applyToCurrentFarm() } }
        reaches(SaveImportTags.MESSAGE) { picked(dependencies(refuse = true)).also { it.createNewFarm() } }
    }

    /** Sweeps the screen over [build]'s model and fails unless each pass reached the phase that draws [tag]. */
    private fun reaches(tag: String, build: () -> SaveImportModel) = sweep.screen(
        open = { compose.onNodeWithTag(tag).assertExists() },
    ) { Screen(remember { build() }) }

    // German words

    @Test
    fun germanCountsAndPositions() {
        L10nTestAssets.use("de")
        val preview = picked(dependencies()).state.value.preview!!
        val titles = preview.categories.associate { it.id to it.title }
        assertEquals("Freundschaft: Ehepartner: Penny, Herzen bei 3 Dorfbewohnern geändert, +1 in Beziehung, " +
            "1 nicht mehr in Beziehung", titles[ImportCategory.FRIENDSHIP])
        assertEquals("Ziele für die Monsterjagd: Kills bei 2 Zielen geändert", titles[ImportCategory.MONSTERS])
        assertEquals("Versendet: +1 versendet", titles[ImportCategory.SHIPPED])
        assertTrue(preview.categories.single { it.id == ImportCategory.FRIENDSHIP }.added.contains("Penny: 6 Herzen"))
        assertTrue(preview.categories.single { it.id == ImportCategory.CRAFTING }.added.contains("Gelernt: Chest"))
        assertTrue(preview.facts.contains("Datum: Summer 17, Jahr 3"))
        assertTrue(preview.players.map { it.title }.toString(), preview.players.any { it.title == "Ben: neuer Spieler, 1 Änderung" })
        assertTrue(preview.players.any { it.title.startsWith("Ana (Annie in der App): ") })
        assertTrue(preview.warnings.contains(
            "Die SaveGameInfo-Datei nennt Nobody, die Farm-Datei aber Mira; die Farm-Datei wird verwendet.",
        ))
        assertTrue(preview.notTracked.toString(), preview.notTracked.containsAll(
            listOf("Geheime Notiz #30", "Remixed Bündel werden noch nicht importiert: Rare Crops", "Gegenstand 999"),
        ))
    }

    /** A model kept while the language changes (a screen's holder) shows none of the old words. */
    @Test
    fun aKeptModelFollowsTheLanguage() {
        val preview = picked(dependencies())
        val applied = picked(dependencies()).also { it.applyToCurrentFarm() }
        val failed = picked(dependencies(read = { throw SaveParseError.NotASaveFolder }))
        val unnamed = picked(dependencies(storedName = "Unnamed"))
        fun words() = listOf(
            preview.state.value.preview!!.facts.first(),
            preview.state.value.preview!!.categories.first().title,
            preview.applyTitle,
            (applied.state.value.phase as SaveImportPhase.Applied).title,
            (applied.state.value.phase as SaveImportPhase.Applied).lines.first(),
            (failed.state.value.phase as SaveImportPhase.Failed).title,
            unnamed.state.value.farmName,
        )
        assertEquals(
            listOf(
                "Farmer: Mira", "Date: Spring 1, Year 1 → Summer 17, Year 3", "Apply to “Willow Farm”",
                "Imported into “Willow Farm”", "Date: Spring 1, Year 1 → Summer 17, Year 3", "Not a save", "Unnamed Farm",
            ),
            words(),
        )
        L10nTestAssets.use("de")
        assertEquals(
            listOf(
                "Farmer: Mira", "Datum: Spring 1, Jahr 1 → Summer 17, Jahr 3", "Auf „Willow-Farm“ anwenden",
                "In „Willow-Farm“ importiert", "Datum: Spring 1, Jahr 1 → Summer 17, Jahr 3", "Kein Spielstand",
                "Unbenannte Farm",
            ),
            words(),
        )
    }

    /**
     * The empty farm is cached for every language (BACKLOG: a model kept over a change), so it holds English names and
     * the preview translates them as it draws: built in one language, drawn in the other, both ways.
     */
    @Test
    fun theCachedEmptyFarmIsEnglishAndThePreviewIsDrawnInTheLanguageOfNow() {
        for ((built, drawn) in listOf("de" to "en", "en" to "de")) {
            val use = { language: String -> if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language) }
            use(built)
            val guideData = GuideDataTestFiles.guideData() // A new cache.
            val farm = runBlocking { SaveImportMappingBuilder.emptyFarm(guideData) }
            val note = farm.secretNotes.known.entries.first()
            val recipe = farm.crafting.known.entries.first()
            assertTrue(note.value, note.value.startsWith("Secret Note #"))
            assertTrue(recipe.value, recipe.value.startsWith("Learned: "))

            use(drawn)
            val diff = FarmImportDiff(
                mapOf(
                    ImportCategory.SECRET_NOTES to CategoryDiff(toComplete = setOf(note.key)),
                    ImportCategory.CRAFTING to CategoryDiff(toComplete = setOf(recipe.key)),
                ),
            )
            val preview = SaveImportPreview.make(upToDateSnapshot(), diff, farm, { null })
            val number = note.value.removePrefix("Secret Note #")
            val name = recipe.value.removePrefix("Learned: ")
            val words = preview.categories.flatMap { it.added }
            val expected = if (drawn == "de") {
                listOf("Gelernt: $name", "Geheime Notiz #$number")
            } else {
                listOf("Learned: $name", "Secret Note #$number")
            }
            assertEquals("built in $built, drawn in $drawn", expected, words)
        }
    }

    /** iOS says "iPhone" in the help; neither Android's English nor a translation does (BACKLOG 14.1.12). */
    @Test
    fun noTranslationSaysIPhone() {
        for (language in L10n.LANGUAGES + "en") {
            if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
            val words = listOf(SaveImportHelp.INTRO) + SaveImportHelp.lines
            assertTrue("$language: $words", words.none { "iPhone" in it })
        }
    }

    // Writes

    /**
     * The same save, imported in German and in English, stores the same data: a new farm and an apply. The German
     * preview is German and still lists what the app does not track.
     */
    @Test
    fun importingInGermanStoresWhatEnglishStores() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val preferences = context.getSharedPreferences("save-import-l10n-test", Context.MODE_PRIVATE)
        val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
        val guideData = GuideDataTestFiles.guideData()

        /** What farm [id] holds, without its own id and the import's time. */
        suspend fun stored(id: Long): List<Any?> {
            val farm = store.farms().first().single { it.id == id }
            val rows = room.db.getTrackerProgressDao().allRows(id)
                .filterNot { it.entityId == SaveImportRecord.LAST_IMPORTED_AT }
                .map { listOf(it.domain, it.entityId, it.playerId, it.completed, it.intValue, it.textValue) }
                .sortedBy { it.toString() }
            return listOf(farm.name, farm.context, rows)
        }

        val dates = mutableMapOf<String, String>()
        val notTracked = mutableMapOf<String, List<String>>()
        val germanNotes = mutableListOf<String>()
        val rosters = mutableListOf<List<String>>()

        /** [off]: with the museum and Ana switched off, as a player would on the preview. */
        suspend fun import(language: String, items: List<SaveImportItem>, off: Boolean): List<Any?> {
            if (language == "en") L10n.use("en", null) else L10nTestAssets.use(language)
            suspend fun read(): SaveImportModel {
                val model = SaveImportModel(
                    saveImportDependencies(store, guideData) {},
                    CoroutineScope(Dispatchers.Unconfined),
                )
                model.handlePicked(Result.success(items))!!.join()
                assertEquals(SaveImportPhase.Preview, model.state.value.phase)
                dates[language] = model.state.value.preview!!.facts[2]
                notTracked[language] = model.state.value.preview!!.notTracked
                if (off) {
                    model.setCategory(ImportCategory.MUSEUM, false)
                    model.setPlayer(CoopSaveFixture.ANA_ID, false)
                }
                return model
            }
            store.selectFarm(store.createFarm("Target", FarmType.Standard))
            val target = store.currentFarm().first()!!.id
            // Ben already plays on this farm: the save's Ben is matched to them, not added again.
            CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
                .addPlayer(target, PlayerRecord("farmhand-ben", "Ben", uniqueMultiplayerId = CoopSaveFixture.BEN_ID))
            read().applyToCurrentFarm()!!.join()
            val applied = stored(target)
            // Against the new, still empty farm again, so "Create" has a preview.
            store.selectFarm(store.createFarm("Spare", FarmType.Standard))
            val before = store.farms().first().map { it.id }.toSet()
            read().createNewFarm()!!.join()
            val created = store.farms().first().map { it.id }.single { it !in before }
            val museum = room.db.getTrackerProgressDao().allRows(target).filter { it.domain == TrackerDomains.MUSEUM }
            assertEquals("the museum's rows: $museum", off, museum.isEmpty())
            rosters += CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
                .players(target).first().map { it.name }
            return listOf(applied, stored(created))
        }

        runBlocking {
            withTimeout(120_000) {
                store.ensureFirstFarm()
                for (off in listOf(false, true)) {
                    for (save in listOf(pc16(), coop16())) {
                        notTracked.clear()
                        val english = import("en", save, off)
                        val german = import("de", save, off)
                        assertTrue("nothing was stored", english.toString().contains("saveImport"))
                        assertEquals(english, german)
                        assertTrue(dates.toString(), dates.getValue("de").startsWith("Datum: "))
                        assertEquals(notTracked.getValue("en").size, notTracked.getValue("de").size)
                        germanNotes += notTracked.getValue("de")
                    }
                    // The co-op save, last: Ben once, and Ana unless switched off. The other save has no farmhand to add.
                    val farmhands = if (off) listOf("Ben") else listOf("Ben", "Ana")
                    assertEquals(rosters.toString(), (listOf("") + farmhands).sorted(), rosters.last().sorted())
                }
                assertTrue(germanNotes.toString(), "Geheime Notiz #900" in germanNotes)
            }
        }
    }

    private fun folder(name: String, farm: ByteArray, info: ByteArray): List<SaveImportItem> = listOf(
        SaveImportItem.Folder(
            name,
            listOf(
                SaveFolderEntry(name) { farm.inputStream() },
                SaveFolderEntry("SaveGameInfo") { info.inputStream() },
            ),
        ),
    )

    /** The `pc16` save with a Secret Note the app has no entry for, so that the preview has an unmapped note. */
    private fun pc16(): List<SaveImportItem> {
        val farm = SaveFixtures.text("pc16.farm").replace("<secretNotesSeen>", "<secretNotesSeen><int>900</int>")
        return folder(SaveFixtures.FOLDER_NAME, farm.toByteArray(), SaveFixtures.bytes("pc16.SaveGameInfo"))
    }

    private fun coop16() = folder(
        CoopSaveFixture.FOLDER,
        CoopSaveFixture.committed(CoopSaveFixture.FOLDER),
        CoopSaveFixture.committed("SaveGameInfo"),
    )

    // The bed

    @Composable
    private fun Screen(model: SaveImportModel) {
        StardewTheme(darkTheme = false) { SaveImportScreen(model, farmName = "Willow Farm") }
    }

    private fun click(tag: String) {
        compose.onNode(hasTestTag(tag)).performClick()
        compose.waitForIdle()
    }

    private fun expandEverything() {
        for (category in ImportCategory.entries) {
            val button = compose.onAllNodes(hasTestTag(SaveImportTags.expand(category)))
            if (button.fetchSemanticsNodes().isNotEmpty()) click(SaveImportTags.expand(category))
        }
    }

    private fun model(dependencies: SaveImportDependencies) =
        SaveImportModel(dependencies, CoroutineScope(Dispatchers.Unconfined), ioDispatcher = Dispatchers.Unconfined)

    private fun picked(dependencies: SaveImportDependencies) = model(dependencies).also {
        it.handlePicked(Result.success(listOf(SaveImportItem.File("save") { null })))
    }

    private fun dependencies(
        clearing: Boolean = false,
        read: ((List<SaveImportItem>) -> SaveSnapshot)? = null,
        farm: CurrentFarmState = farm(clearing),
        storedName: String = "Willow",
        farmExists: Boolean = true,
        refuse: Boolean = false,
    ) = SaveImportDependencies(
        read = read ?: { snapshot(clearing) },
        currentFarm = { if (farmExists) SaveImportCurrentFarm(storedName, farm) else null },
        emptyFarm = { farm(clearing).let { it.copy(fish = it.fish.copy(done = emptySet())) } },
        mapping = { mapping },
        knownPlayers = {
            KnownCoopPlayers(
                players = mapOf(
                    "2" to KnownCoopPlayers.Player("Annie", farm(clearing)),
                    "3" to KnownCoopPlayers.Player("Cal", farm(clearing)),
                ),
                removed = setOf("4"),
            )
        },
        itemNames = { { _: String -> null } },
        applyToCurrent = { _, _, _, _ -> if (refuse) error("refused") },
        createFarm = { _, _, _, _ -> if (refuse) error("refused") },
    )

    private val springOne = SaveFarmDate(day = 1, season = SaveSeason.SPRING, year = 1)

    private val mapping = SaveImportMapping(
        fish = mapOf("(O)145" to "Sunfish"),
        dishes = mapOf("(O)194" to "egg"),
        museum = mapOf("(O)60" to "emerald", "(O)100" to "amphora"),
        villagers = mapOf("Penny" to "penny", "Haley" to "haley", "Abigail" to "abigail"),
        bundles = listOf(
            MappedBundle("Spring", listOf(MappedSlot("(O)16", 0, null, "wood"), MappedSlot("(O)18", 0, null, "stone"))),
        ),
        craftingRecipes = mapOf("Chest" to "130", "Furnace" to "13"),
        shipping = mapOf("(O)24" to "parsnip"),
        secretNotes = mapOf(1 to "note-1"),
        monsterGoals = mapOf("green-slime" to listOf("slimes")),
        masteries = mapOf(0 to "farming", 1 to "foraging"),
    )

    /** The farm the save changes; with [clearing] it has a spouse, the remixed bundles and Joja to take away. */
    private fun farm(clearing: Boolean) = CurrentFarmState(
        date = if (clearing) springOne.copy(season = SaveSeason.WINTER) else springOne,
        farmType = null,
        isJojaMember = clearing,
        remixedBundles = clearing,
        communityCenter = CategoryState(mapOf("wood" to "Wood (Spring)", "stone" to "Stone (Spring)"), setOf("stone")),
        museum = CategoryState(mapOf("emerald" to "Emerald", "amphora" to "Amphora"), setOf("amphora")),
        fish = CategoryState(mapOf("Sunfish" to "Sunfish")),
        cooking = CategoryState(mapOf("egg" to "Fried Egg")),
        friendship = FriendshipState(
            known = mapOf("penny" to "Penny", "haley" to "Haley", "abigail" to "Abigail"),
            hearts = mapOf("haley" to 3),
            spouse = "haley",
            dating = setOf("haley"),
        ),
        crafting = CategoryState(
            mapOf(
                CraftingImportKey.learned("130") to SaveImportKeys.LEARNED_NAME_PREFIX + "Chest",
                CraftingImportKey.crafted("130") to SaveImportKeys.CRAFTED_NAME_PREFIX + "Chest",
                CraftingImportKey.learned("13") to SaveImportKeys.LEARNED_NAME_PREFIX + "Furnace",
            ),
            setOf(CraftingImportKey.learned("13")),
        ),
        shipped = CategoryState(mapOf("parsnip" to "Parsnip")),
        secretNotes = CategoryState(mapOf("note-1" to "Note One")),
        monsters = KillsState(mapOf("slimes" to "Slimes", "bats" to "Bats"), mapOf("bats" to 3)),
        mastery = CategoryState(mapOf("farming" to "Farming Mastery", "foraging" to "Foraging Mastery"), setOf("foraging")),
    )

    private val header = SaveHeader(
        gameVersion = "1.6.15",
        farmerName = "Mira",
        farmName = "Willow",
        day = 17,
        season = SaveSeason.SUMMER,
        year = 3,
        farmType = SaveFarmType.WILDERNESS,
        money = 0,
        totalMoneyEarned = 0,
        uniqueMultiplayerId = "1",
        warnings = listOf(
            SaveParseWarning.UnrecognisedFarmType("99"),
            SaveParseWarning.SaveGameInfoMismatch("Nobody", "Mira"),
        ) + listOf(
            "CommunityCenter", "LibraryMuseum", "fishCaught", "recipesCooked", "friendshipData", "mailReceived",
            "cookingRecipes", "craftingRecipes", "basicShipped", "goldenWalnutsFound", "secretNotesSeen",
            "specificMonstersKilled", "achievements",
        ).map(SaveParseWarning::MissingSection),
    )

    private val playerSections = listOf(
        "fishCaught", "recipesCooked", "friendshipData", "craftingRecipes", "basicShipped", "secretNotesSeen",
        "specificMonstersKilled",
    )

    private fun farmhand(name: String, id: String, fish: Boolean) = SaveFarmhand(
        name,
        id,
        SaveSnapshot(
            header = header,
            fishCaught = if (fish) mapOf("(O)145" to 1) else emptyMap(),
            warnings = playerSections.filter { !fish || it != "fishCaught" }.map(SaveParseWarning::MissingSection),
        ),
    )

    private fun snapshot(clearing: Boolean) = SaveSnapshot(
        header = if (clearing) header.copy(season = SaveSeason.FALL) else header,
        bundleProgress = mapOf(0 to listOf(true, false)),
        bundles = mapOf(
            0 to SaveBundleDefinition(
                "Pantry/0", "Pantry", 0, "Spring",
                listOf(SaveBundleSlot("(O)16", 1, 0), SaveBundleSlot("(O)18", 1, 0)), 2,
            ),
        ),
        isJojaMember = !clearing,
        museumDonations = setOf("(O)60"),
        fishCaught = mapOf("(O)145" to 1),
        cooked = mapOf("(O)194" to 1),
        craftingKnown = mapOf("Chest" to 1),
        shipped = mapOf("(O)24" to 1),
        goldenWalnutsFound = 5,
        secretNotesSeen = setOf(1, 30),
        friendship = mapOf(
            "Penny" to SaveFriendship(
                1500,
                if (clearing) SaveFriendshipStatus.Friendly else SaveFriendshipStatus.Married,
            ),
            "Abigail" to SaveFriendship(0, SaveFriendshipStatus.Dating),
        ).filterKeys { !clearing || it == "Penny" },
        monsterKills = mapOf("Green Slime" to 42),
        achievements = setOf(1, 2),
        masteryExp = 1,
        masteryClaimed = setOf(0),
        unmappedKeys = if (clearing) listOf("basicShipped:(O)999") else listOf("basicShipped:(O)999", "bundleData:Rare Crops"),
        farmhands = listOf(
            farmhand("Ben", "5", fish = true),
            farmhand("Ana", "2", fish = true),
            farmhand("Cal", "3", fish = false),
            farmhand("Dee", "4", fish = true),
        ),
        skippedFarmhands = listOf(
            SaveSkippedFarmhand("Nobody", SaveSkippedFarmhand.Reason.NO_UNIQUE_MULTIPLAYER_ID),
            SaveSkippedFarmhand("Twin", SaveSkippedFarmhand.Reason.DUPLICATE_ID),
            SaveSkippedFarmhand("Extra", SaveSkippedFarmhand.Reason.OVER_LIMIT),
        ),
    )

    /** A save that changes nothing on [upToDateFarm], with a note and an information row to show. */
    private fun upToDateSnapshot() = SaveSnapshot(
        header = header.copy(warnings = emptyList()),
        goldenWalnutsFound = 5,
        unmappedKeys = listOf("basicShipped:(O)999"),
        warnings = listOf(
            "CommunityCenter", "mailReceived", "LibraryMuseum", "fishCaught", "recipesCooked", "friendshipData",
            "craftingRecipes", "secretNotesSeen", "specificMonstersKilled", "achievements",
        ).map(SaveParseWarning::MissingSection),
    )

    private fun upToDateFarm() = farm(false).copy(
        date = SaveFarmDate(17, SaveSeason.SUMMER, 3),
        farmType = SaveFarmType.WILDERNESS,
    )
}
