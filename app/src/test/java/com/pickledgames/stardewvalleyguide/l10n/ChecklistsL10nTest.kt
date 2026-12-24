package com.pickledgames.stardewvalleyguide.l10n

import com.pickledgames.stardewvalleyguide.ui.quests.ActiveOrdersMetric
import com.pickledgames.stardewvalleyguide.quests.specialOrderRows
import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingList
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.ShoppingSourceGroup
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishLocationFilter
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishWeatherFilter
import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingStrings
import com.pickledgames.stardewvalleyguide.crafting.CraftingUnlockKind
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.extras.BooksListModel
import com.pickledgames.stardewvalleyguide.extras.ExtrasProgress
import com.pickledgames.stardewvalleyguide.extras.ExtrasStrings
import com.pickledgames.stardewvalleyguide.extras.FishPondDetailModel
import com.pickledgames.stardewvalleyguide.extras.FishPondsRootModel
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.quests.QuestsProgress
import com.pickledgames.stardewvalleyguide.quests.QuestsStrings
import com.pickledgames.stardewvalleyguide.quests.SpecialOrderBoard
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.search.providers.secretNoteSearchRows
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesListModel
import com.pickledgames.stardewvalleyguide.secretnotes.secretNoteRows
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsHubRoute
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.BundleScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterStrings
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.ShoppingListScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingDetailScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.cooking.CookingScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishDetailScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.fishing.FishingStrings
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumDetailScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumScreen
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingDetailScreen
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingListScreen
import com.pickledgames.stardewvalleyguide.ui.crafting.MaterialsPickerScreen
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.extras.BookDetailScreen
import com.pickledgames.stardewvalleyguide.ui.extras.BookDetailTags
import com.pickledgames.stardewvalleyguide.ui.extras.BooksListScreen
import com.pickledgames.stardewvalleyguide.ui.extras.ExtrasScreenStrings
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondScreen
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondsRootScreen
import com.pickledgames.stardewvalleyguide.ui.extras.FishPondsRoutes
import com.pickledgames.stardewvalleyguide.ui.extras.PondListScreen
import com.pickledgames.stardewvalleyguide.ui.extras.RaccoonListScreen
import com.pickledgames.stardewvalleyguide.ui.extras.RaccoonRequestScreen
import com.pickledgames.stardewvalleyguide.ui.quests.QuestDetailMetric
import com.pickledgames.stardewvalleyguide.ui.quests.QuestDetailScreen
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsListScreen
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsRoutes
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsScreenStrings
import com.pickledgames.stardewvalleyguide.ui.quests.SpecialOrdersListScreen
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNoteDetailMetric
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNoteDetailScreen
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesListScreen
import com.pickledgames.stardewvalleyguide.ui.shell.COMING_SOON_TAG
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-663: the Checklists, Crafting, Quests, Secret notes and Extras screens (group `checklists`) in pseudo and German,
 * and the proof that translating them changed no identity: a check-off made in German writes the rows one made in
 * English writes, and every Checklists hub row still opens its screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class ChecklistsL10nTest {

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("checklists-l10n-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val listPreferences =
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val deps = ChecklistsDependencies(
        farmStore = store,
        guideData = guideData,
        listDisplayOptions = ListDisplayOptionsStore(listPreferences),
        sprite = { SpriteResolver.resolve(context, it) },
        openItem = {},
        push = {},
    )
    private var farmId: Long = 0

    /** "Test" is the test's farm name. */
    private val sweep by lazy { sweepOf() }

    /**
     * The Community Center and Fishing pages draw the season's raw name, as iOS does: only their sweeps name the
     * sweep-only group that excuses the four words.
     */
    private val seasonSweep by lazy { sweepOf("checklists-seasons") }

    private fun sweepOf(vararg sweepOnly: String) = L10nSweep(
        compose,
        "checklists",
        "component",
        *sweepOnly,
        seeded = listOf("Test Farm", "Test") + guideNames(),
    )

    /**
     * The guide data's words the screens draw as read, as iOS does (`CraftingViewModels.swift:124` category and unlock
     * text, `CommunityCenterJoja.swift:83` project name): the sweep's own guide list leaves out those that are also
     * catalog keys ("Chest", "Greenhouse", "Known from the start").
     */
    private fun guideNames(): List<String> {
        val json = com.squareup.moshi.Moshi.Builder().build().adapter(Any::class.java)
        val out = LinkedHashSet<String>()
        fun walk(fields: Set<String>, field: Any?, node: Any?) {
            when (node) {
                is Map<*, *> -> node.forEach { (key, value) -> walk(fields, key, value) }
                is List<*> -> node.forEach { walk(fields, field, it) }
                is String -> if (field in fields) out += node
            }
        }
        for ((table, fields) in DRAWN) {
            walk(fields, null, json.fromJson(java.io.File("src/main/assets/guidedata/$table.json").readText()))
        }
        return out.toList()
    }

    @Before
    fun setUp() {
        listPreferences.edit().clear().commit()
        farmId = newFarm()
    }

    private fun newFarm(): Long {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
        return id
    }

    @Composable
    private fun Host(content: @Composable () -> Unit) {
        StardewTheme(darkTheme = false, language = "en") { WithTestShell(store, guideData) { content() } }
    }

    /**
     * Draws [content], waits for [data] and checks all three passes. [data] is a guide-data word (the same in every
     * language) that only the loaded page draws: a detail page's bar title is drawn before its body loads.
     */
    private fun screen(
        data: String,
        open: () -> Unit = {},
        with: L10nSweep = sweep,
        content: @Composable () -> Unit,
    ) {
        with.screen(
            open = {
                open()
                waitForText(data)
            },
        ) { Host(content) }
    }

    private fun waitForText(data: String) {
        try {
            compose.waitUntil(TIMEOUT) { sweep.texts().any { it.contains(data, ignoreCase = true) } }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("'$data' never drawn: ${sweep.texts().take(40)}", e)
        }
    }

    /** Waits for the header's button (it is drawn with the list), opens the sheet and proves it is up. */
    private fun openFilterSheet() {
        val button = hasContentDescription(StardewComponentStrings.SORT_AND_FILTER, substring = true)
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button)[0].performClick()
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(StardewFilterSheetMetric.TEST_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * The special orders' default filters leave the list empty on a new farm, and its own row clears them. The choice
     * is saved, so only the first pass finds the row.
     */
    private fun clearFilters(data: String) {
        val row = hasText(StardewComponentStrings.NO_MATCHES)
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty() || sweep.texts().any { it.contains(data) }
        }
        if (compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty()) compose.onAllNodes(row)[0].performClick()
    }

    /** Opens the first remixed slot's "Change" menu and proves it is up. */
    private fun openChangeMenu() {
        val words = CommunityCenterStrings.CHANGE
        val button = hasClickAction() and (hasText(words, substring = true) or hasContentDescription(words, substring = true))
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button)[0].performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(isPopup()).fetchSemanticsNodes().isNotEmpty() }
    }

    // The sweeps

    @Test
    fun communityCenter_listAndBundle() {
        val list = @Composable { CommunityCenterScreen(deps, ShellTab.Checklists) }
        val bundle = @Composable { BundleScreen(deps, ShellTab.Checklists, "Spring Crops Bundle") }
        screen("Prismatic Shard", with = seasonSweep, content = list)
        screen("Prismatic Shard", ::openFilterSheet, seasonSweep, list)
        screen("Parsnip", with = seasonSweep, content = bundle)
        screen("Parsnip", ::openFilterSheet, seasonSweep, bundle)
    }

    /** Its own test: the shopping list translates its season words, so its sweep excuses none. */
    @Test
    fun communityCenter_shoppingList() {
        screen("Parsnip") { ShoppingListScreen(deps) }
        screen("Parsnip", ::openFilterSheet) { ShoppingListScreen(deps) }
    }

    @Test
    fun communityCenter_remixed() {
        runBlocking { store.updateContext(farmId) { it.copy(remixedBundles = true) } }
        val list = @Composable { CommunityCenterScreen(deps, ShellTab.Checklists) }
        screen("Prismatic Shard", with = seasonSweep, content = list)
        screen("Prismatic Shard", ::openChangeMenu, seasonSweep, list)
    }

    @Test
    fun communityCenter_joja() {
        runBlocking { store.updateContext(farmId) { it.copy(route = FarmRoute.JOJA) } }
        screen("Greenhouse") { CommunityCenterScreen(deps, ShellTab.Checklists) }
        screen("Greenhouse", ::openFilterSheet) { CommunityCenterScreen(deps, ShellTab.Checklists) }
    }

    @Test
    fun museum_listAndDetails() {
        screen("Emerald") { MuseumScreen(deps, ShellTab.Checklists) }
        screen("Emerald", ::openFilterSheet) { MuseumScreen(deps, ShellTab.Checklists) }
        screen("primordial toad") { MuseumDetailScreen(deps, ShellTab.Checklists, "artifact:amphibian-fossil") }
        screen("meteorites") { MuseumDetailScreen(deps, ShellTab.Checklists, "lostbook:1") }
    }

    @Test
    fun fishing_listAndDetail() {
        screen("Anchovy", with = seasonSweep) { FishingScreen(deps, ShellTab.Checklists) }
        screen("Anchovy", ::openFilterSheet, seasonSweep) { FishingScreen(deps, ShellTab.Checklists) }
        screen("Inflates when threatened", with = seasonSweep) { FishDetailScreen(deps, ShellTab.Checklists, "(O)128") }
    }

    @Test
    fun cooking_listAndDetail() {
        screen("Fried Egg") { CookingScreen(deps) }
        screen("Fried Egg", ::openFilterSheet) { CookingScreen(deps) }
        screen("Starter") { CookingDetailScreen("(O)194", deps) }
    }

    @Test
    fun crafting_listDetailAndMaterials() {
        screen("Bee House") { CraftingListScreen(deps) }
        screen("Bee House", ::openFilterSheet) { CraftingListScreen(deps) }
        screen("Maple Syrup") { CraftingDetailScreen("(BC)10", ShellTab.Checklists, deps) }
        screen("Wood") { MaterialsPickerScreen(deps) }
    }

    @Test
    fun quests_listBoardsAndDetail() {
        val quests = @Composable { QuestsListScreen(deps, ShellTab.Checklists) }
        val town = @Composable { SpecialOrdersListScreen(deps, ShellTab.Checklists, SpecialOrderBoard.TOWN) }
        val qi = @Composable { SpecialOrdersListScreen(deps, ShellTab.Checklists, SpecialOrderBoard.QI) }
        screen("Introductions", content = quests)
        screen("Introductions", ::openFilterSheet, content = quests)
        screen("18", content = town)
        screen("18", ::openFilterSheet, content = town)
        screen("Curious Substance", { clearFilters("Curious Substance") }, content = town)
        screen("10", content = qi)
        screen("10", ::openFilterSheet, content = qi)
        screen("Danger In The Deep", { clearFilters("Danger In The Deep") }, content = qi)
        screen("void essence") { QuestDetailScreen(deps, ShellTab.Checklists, "a-dark-reagent") }
        screen("ectoplasm") { QuestDetailScreen(deps, ShellTab.Checklists, "a-curious-substance") }
    }

    /** An order under way: the card with Complete and Remove, the row's "Active" badge, and the order's page. */
    @Test
    fun quests_anOrderUnderWay() {
        val id = "a-curious-substance"
        runBlocking {
            val order = guideData.specialOrderRows().single { it.id == id }
            QuestsProgress(store, farmId).start(order, FarmDate(day = 2, season = Season.SPRING))
        }
        val town = @Composable { SpecialOrdersListScreen(deps, ShellTab.Checklists, SpecialOrderBoard.TOWN) }
        fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        screen("ectoplasm", { waitForTag(ActiveOrdersMetric.removeTag(id)) }, content = town)
        screen("ectoplasm", { waitForTag(ActiveOrdersMetric.removeTag(id)) }) {
            QuestDetailScreen(deps, ShellTab.Checklists, id)
        }
    }

    @Test
    fun secretNotes_listAndDetail() {
        val notes = @Composable { SecretNotesListScreen(deps, ShellTab.Checklists) }
        screen("villager's favourite things", content = notes)
        screen("villager's favourite things", ::openFilterSheet, content = notes)
        screen("diary page") { SecretNoteDetailScreen(deps, ShellTab.Checklists, "note-1") }
    }

    /**
     * "Secret Note" is a guide word, so a sweep excuses "Secret Note #1": the row and the page's title are read here.
     */
    @Test
    fun secretNoteTitlesAreGermanOnTheListAndThePage() {
        L10nTestAssets.use("de")
        var page by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            Host {
                if (page) {
                    SecretNoteDetailScreen(deps, ShellTab.Checklists, "note-1")
                } else {
                    SecretNotesListScreen(deps, ShellTab.Checklists)
                }
            }
        }
        waitForText("Geheime Notiz #1")
        compose.runOnUiThread { page = true }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(SecretNoteDetailMetric.FOUND_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        assertTrue(sweep.texts().toString(), sweep.texts().any { it == "Geheime Notiz #1" })
    }

    @Test
    fun raccoonAndBooks() {
        val raccoon = @Composable { RaccoonListScreen(deps) }
        val books = @Composable { BooksListScreen(deps) }
        screen("5", content = raccoon)
        screen("Seeds for the season") { RaccoonRequestScreen(deps, "1") }
        finishTheStumpQuest()
        screen("Smoked fish", content = raccoon)
        screen("Smoked fish", ::openFilterSheet, content = raccoon)
        screen("Animal Catalogue", content = books)
        screen("Animal Catalogue", ::openFilterSheet, content = books)
        screen("Marnie") { BookDetailScreen(deps, "animal-catalogue") }
    }

    @Test
    fun fishPonds_rootListsAndPond() {
        runBlocking { ExtrasProgress(store, farmId).setCapacity("goby", 3) }
        screen("73") { FishPondsRootScreen(deps, ShellTab.Checklists) }
        screen("Lionfish") { PondListScreen(deps, ShellTab.Checklists, FishPondsRoutes.FISH_KIND) }
        screen("Lionfish", ::openFilterSheet) { PondListScreen(deps, ShellTab.Checklists, FishPondsRoutes.FISH_KIND) }
        screen("Goby") { PondListScreen(deps, ShellTab.Checklists, FishPondsRoutes.MY_PONDS_KIND) }
        screen("Goby", ::openFilterSheet) { PondListScreen(deps, ShellTab.Checklists, FishPondsRoutes.MY_PONDS_KIND) }
        screen("Roe") { FishPondScreen(deps, ShellTab.Checklists, "goby") }
        screen("Roe") { FishPondScreen(deps, ShellTab.Checklists, "pufferfish") }
    }

    // What a sweep cannot see: a guide name or an id in the allow list reads the same as these words

    @Test
    fun german_wordsTheSweepCannotSee() {
        L10nTestAssets.use("de")
        val note = runBlocking { guideData.secretNoteRows() }.first()
        assertEquals(
            listOf(
                "Fische", "Fische", "Meer", "Angeln", "Angelstufe", "Von Anfang an bekannt",
                "Verlorenes Buch", "Verlorene Bücher", "Verlorene Bücher", "Geheime Notiz #1",
                "Frühling", "Sommer", "Herbst", "Winter",
            ),
            listOf(
                FishPondsRootModel.FISH_TITLE,
                ShoppingSourceGroup.FISH.title,
                FishLocationFilter.OCEAN.title,
                FishingStrings.TITLE,
                FishingModel.FISHING_LEVEL_TITLE,
                CraftingStrings.title(CraftingUnlockKind.DEFAULT),
                MuseumCategory.LOST_BOOK.displayName,
                MuseumCategory.LOST_BOOK.sectionTitle,
                SecretNotesListModel.LOST_BOOKS_TITLE,
                note.drawnTitle,
            ) + Season.entries.map { ExtrasStrings.season(it) },
        )
        assertEquals(listOf("Frühling", "Sommer", "Herbst", "Winter"), Season.entries.map { QuestsStrings.season(it) })
    }

    /**
     * The words an `id:` allow entry excuses in the source scan because the same literal is also an id or an art name:
     * the scan would not see one lose its `tr`. Spanish, where every one differs from English.
     */
    @Test
    fun spanish_wordsThatAreAlsoIds() {
        L10nTestAssets.use("es")
        assertEquals(
            listOf(
                "Temporada", "Temporada", "Hora del día", "Lugar", "Clima", "Materiales", "Aprendida", "Categoría",
                "Desbloqueo", "Tipo", "Tipo", "Soluciones", "Mis estanques", "Peces", "Libros", "Misiones", "Misiones",
                "Libro perdido", "Artefacto", "Soleado", "Lluvioso", "Oro", "Salud", "Energía",
            ),
            listOf(
                CommunityCenterListModel.SEASON_SECTION_TITLE,
                FishingModel.SEASON_TITLE,
                FishingModel.TIME_OF_DAY_TITLE,
                FishingModel.LOCATION_TITLE,
                FishingModel.WEATHER_TITLE,
                CraftingStrings.MATERIALS,
                CraftingStrings.LEARNED,
                CraftingStrings.CATEGORY,
                CraftingStrings.UNLOCK,
                MuseumModel.KIND_TITLE,
                BooksListModel.KIND_TITLE,
                SecretNotesListModel.SOLUTIONS_TITLE,
                FishPondsRootModel.MY_PONDS_TITLE,
                FishPondsRootModel.FISH_TITLE,
                ExtrasScreenStrings.BOOKS,
                QuestsScreenStrings.TITLE,
                FishPondDetailModel.QUESTS_TITLE,
                MuseumCategory.LOST_BOOK.displayName,
                MuseumCategory.ARTIFACT.displayName,
                FishWeatherFilter.SUNNY.title,
                FishWeatherFilter.RAINY.title,
                BundleShoppingList.qualityName("gold"),
                CookingModel.HEALTH_TITLE,
                CookingModel.ENERGY_TITLE,
            ),
        )
    }

    @Test
    fun inGerman_theNoteTitleSearchMatchesStaysEnglish() {
        L10nTestAssets.use("de")
        val (note, search) = runBlocking { guideData.secretNoteRows().first() to guideData.secretNoteSearchRows().first() }
        assertEquals("Secret Note #1", note.title)
        assertEquals(search.title, note.title)
    }

    /** "Quests" is the same word in German, so Spanish shows a title translated twice. */
    @Test
    fun inSpanish_anUnknownOrdersBoardIsComingSoonWithItsTitleTranslatedOnce() {
        L10nTestAssets.use("es")
        L10n.clearMisses()
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(store, guideData)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(QuestsRoutes.orders("bogus")) }
        compose.waitForIdle()
        compose.onNodeWithTag(COMING_SOON_TAG).assertExists()
        assertEquals(emptyList<String>(), L10n.misses.toList())
    }

    // German: plurals and positional arguments

    @Test
    fun german_pluralsAndPositionalArguments() {
        L10nTestAssets.use("de")
        assertEquals("Noch 1 Tag", QuestsStrings.daysLeft(1))
        assertEquals("Noch 2 Tage", QuestsStrings.daysLeft(2))
        assertEquals("1 Teich", FishPondsRootModel.pondCount(1))
        assertEquals("2 Teiche", FishPondsRootModel.pondCount(2))
        assertEquals("Frühling 5, Jahr 2", QuestsStrings.date(YEAR_TWO_SPRING_FIVE))
    }

    @Test
    fun english_oneDayLeftIsSingular() {
        assertEquals("1 day left", QuestsStrings.daysLeft(1))
        assertEquals("2 days left", QuestsStrings.daysLeft(2))
    }

    // Identity: check-offs and hub rows

    @Test
    fun aCheckOffInGerman_writesTheRowsOneInEnglishWrites() {
        val english = checkOffEveryTracker()
        L10nTestAssets.use("de")
        farmId = newFarm()
        val german = checkOffEveryTracker()
        assertEquals(TRACKERS, english.size)
        assertEquals(english, german)
    }

    private val generation = androidx.compose.runtime.mutableStateOf(0)
    private val current = androidx.compose.runtime.mutableStateOf<(@Composable () -> Unit)?>(null)
    private var isSet = false

    private fun show(content: @Composable () -> Unit) {
        compose.runOnUiThread {
            current.value = content
            generation.value++
        }
        if (!isSet) {
            isSet = true
            compose.setContent {
                androidx.compose.runtime.key(generation.value) {
                    val owner = androidx.compose.runtime.remember {
                        object : androidx.lifecycle.ViewModelStoreOwner {
                            override val viewModelStore = androidx.lifecycle.ViewModelStore()
                        }
                    }
                    CompositionLocalProvider(
                        androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides owner,
                    ) { Host { current.value?.invoke() } }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun rows(): List<String> = db.getTrackerProgressDao().allRows(farmId)
        .map { "${it.domain}|${it.entityId}|${it.playerId}|${it.completed}|${it.intValue}|${it.textValue}" }

    private val checkBox = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)

    /** Ticks the first box of [content] and returns what the tick wrote. */
    private fun tickFirst(content: @Composable () -> Unit, tag: String? = null): String {
        val before = rows()
        show(content)
        val boxes = SemanticsMatcher("a box") { node ->
            node.config.getOrNull(SemanticsProperties.Role) == Role.Checkbox ||
                node.config.getOrNull(SemanticsActions.CustomActions)?.isNotEmpty() == true
        }
        val matcher = if (tag != null) hasTestTag(tag) else boxes
        try {
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("no box ($tag): ${sweep.texts().take(30)}", e)
        }
        val node = compose.onAllNodes(matcher)[0]
        val actions = node.fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions)
        if (actions.isNullOrEmpty()) {
            node.performSemanticsAction(SemanticsActions.OnClick)
        } else {
            compose.runOnUiThread { actions.first().action() }
        }
        try {
            compose.waitUntil(TIMEOUT) { rows() != before }
        } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("tick wrote nothing: ${node.fetchSemanticsNode().config}", e)
        }
        return (rows() - before.toSet()).joinToString()
    }

    private fun checkOffEveryTracker(): List<String> = listOf(
        tickFirst({ CommunityCenterScreen(deps, ShellTab.Checklists) }),
        tickFirst({ BundleScreen(deps, ShellTab.Checklists, "Spring Foraging Bundle") }),
        tickFirst({ MuseumScreen(deps, ShellTab.Checklists) }),
        tickFirst({ FishingScreen(deps, ShellTab.Checklists) }),
        tickFirst({ CookingScreen(deps) }),
        tickFirst({ CraftingListScreen(deps) }),
        tickFirst({ QuestDetailScreen(deps, ShellTab.Checklists, "introductions") }, QuestDetailMetric.DONE),
        tickFirst({ SecretNoteDetailScreen(deps, ShellTab.Checklists, "note-1") }, SecretNoteDetailMetric.FOUND_TAG),
        tickFirst({ BookDetailScreen(deps, "animal-catalogue") }, BookDetailTags.READ),
        run {
            finishTheStumpQuest()
            tickFirst({ RaccoonListScreen(deps) })
        },
    )

    /** The raccoon's requests have boxes only once The Giant Stump quest is done. */
    private fun finishTheStumpQuest() = runBlocking {
        val progress = QuestsProgress(store, farmId)
        if (!progress.isQuestDone("the-giant-stump")) progress.toggleQuest("the-giant-stump")
    }

    @Test
    fun inGerman_everyChecklistsHubRowOpensItsScreen() {
        L10nTestAssets.use("de")
        lateinit var nav: NavHostController
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(store, guideData)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        for (row in ChecklistsHubRoute.entries) {
            compose.onNode(
                hasContentDescription(trc("AppShell", row.title)) and hasClickAction() and
                    hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
            ).performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(row.title, "tab/Checklists/${row.slug}", compose.runOnIdle { ShellNavigator(nav).currentRoute() })
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
        }
        assertTrue(ChecklistsHubRoute.entries.isNotEmpty())
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val TRACKERS = 10
        /** The guide tables these screens draw, each with its drawn fields. */
        val DRAWN = mapOf(
            "Items" to setOf("name"),
            "Bundles" to setOf("name", "text"),
            "CraftingRecipes" to setOf("name", "category", "text"),
            "Fish" to setOf("name", "locations", "behavior"),
            "JojaProjects" to setOf("name", "text"),
            "Quests" to setOf("name", "text", "giverName"),
            "SpecialOrders" to setOf("name", "text", "requesterName"),
            "RaccoonRequests" to setOf("label"),
            "Books" to setOf("name"),
        )
        val YEAR_TWO_SPRING_FIVE = FarmDate(112 + 4)
    }
}
