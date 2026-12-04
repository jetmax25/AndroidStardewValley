package com.pickledgames.stardewvalleyguide.ui.secretnotes

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNoteRewardRow
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-334: a note's reward row draws its item's sprite by id only (iOS `ItemSpriteLookup`): an id with no sprite key
 * draws the blank frame, never an asset that happens to share the reward's name.
 *
 * ASV-444 (BACKLOG 11.9.6): the cases drive the page itself ([SecretNoteDetailScreen]) over the real item graph and
 * sprite manifest, with `SecretNotes.json`'s [NOTE] rewarding the items under test, and assert what the reward row
 * draws: the art the page asks [StardewArtCache] to decode (its decoder is recorded; the cache is emptied first, so
 * every art the page draws is decoded again). Only the reward rows draw item art on this page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class SecretNoteDetailScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val graph: ItemGraph = runBlocking { guideData.itemGraph() }
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("secret-note-detail-test", Context.MODE_PRIVATE),
        room.io,
    )

    /** Every drawable the page decoded, by resource id. */
    private val decoded = CopyOnWriteArrayList<Int>()
    private val realDecoder = StardewArtCache.decoder
    private val artIdle = object : IdlingResource {
        override val isIdleNow: Boolean get() = StardewArtCache.isIdle
    }

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        StardewArtCache.clear()
        StardewArtCache.decoder = { resources, id, options ->
            decoded += id
            realDecoder(resources, id, options)
        }
        compose.registerIdlingResource(artIdle)
    }

    @After
    fun tearDown() {
        compose.unregisterIdlingResource(artIdle)
        StardewArtCache.decoder = realDecoder
    }

    // Hosts

    /** [NOTE]'s page alone, rewarding [rewardIds], its solution revealed so the reward rows draw. */
    private fun showNoteRewarding(vararg rewardIds: String) {
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = notesRewarding(rewardIds.toList()),
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { SecretNoteDetailScreen(deps, ShellTab.Checklists, NOTE) } }
        }
        waitForTag(SecretNoteDetailMetric.REVEAL_TAG)
        compose.onNodeWithTag(SecretNoteDetailMetric.REVEAL_TAG).performScrollTo().performClick()
        rewardIds.forEach { waitForTag(SecretNoteDetailMetric.rewardTag(it)) }
        compose.waitForIdle()
    }

    /** The real tables with `SecretNotes.json`'s [NOTE] rewarding [rewardIds]. */
    private fun notesRewarding(rewardIds: List<String>): GuideData {
        val dir = GuideDataTestFiles.assetsDir
        val notes = JSONObject(File(dir, "SecretNotes.json").readText())
        val rows = notes.getJSONArray("rows")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            if (row.getString("id") == NOTE) row.put("rewardItemIds", JSONArray(rewardIds))
        }
        val text = notes.toString()
        return GuideData(GuideDataSource { path ->
            if (path == "SecretNotes.json") ByteArrayInputStream(text.toByteArray()) else File(dir, path).inputStream()
        })
    }

    private fun waitForTag(tag: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    /** The drawable [name] resolves to; the premise of each case is that it has one. */
    private fun art(name: String): Int = checkNotNull(SpriteResolver.find(context, name)) { "no sprite named $name" }

    // Cases

    @Test
    fun aRewardWhoseIdHasNoSprite_drawsThePlaceholder_evenWhenItsNameIsAnAsset() {
        // An id the item graph lacks is named by the id itself; "Parsnip" is also an asset the manifest resolves, so a
        // row falling back to its name would draw it.
        assertNull(graph.item(BARE_PARSNIP))
        val parsnipArt = art(BARE_PARSNIP)

        showNoteRewarding(BARE_PARSNIP)

        assertTrue("decoded $decoded; Parsnip's art is ${parsnipArt}", parsnipArt !in decoded)
    }

    @Test
    fun anItemInTheGraphWithNoSpriteKey_drawsThePlaceholder_evenWhenItsNameIsAnAsset() {
        // BACKLOG 11.9.6 names "(O)102": in the graph, no sprite key, and a name the manifest resolves.
        val lostBook = checkNotNull(graph.item(LOST_BOOK))
        assertNull(lostBook.spriteKey)
        val nameArt = art(lostBook.name)

        showNoteRewarding(LOST_BOOK)

        assertTrue("decoded $decoded; ${lostBook.name}'s art is $nameArt", nameArt !in decoded)
    }

    @Test
    fun aRewardWithASpriteKey_drawsIt() {
        val parsnip = checkNotNull(graph.item(PARSNIP))
        val spriteKey = checkNotNull(parsnip.spriteKey)
        val keyArt = art(spriteKey)

        showNoteRewarding(PARSNIP)

        compose.waitUntil(TIMEOUT) { keyArt in decoded }
        assertTrue(keyArt in decoded)
    }

    /** The page's sprite helper before the item graph is read: the blank frame, whatever the reward is named. */
    @Test
    fun beforeTheGraphIsRead_theHelperDrawsNoSprite() {
        assertNotNull(SpriteResolver.find(context, "Parsnip"))
        assertNull(SecretNoteDetailMetric.sprite(SecretNoteRewardRow(PARSNIP, "Parsnip"), null))
        assertEquals(graph.item(PARSNIP)!!.spriteKey, SecretNoteDetailMetric.sprite(SecretNoteRewardRow(PARSNIP, "Parsnip"), graph))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val NOTE = "note-13"
        const val BARE_PARSNIP = "Parsnip"
        const val LOST_BOOK = "(O)102"
        const val PARSNIP = "(O)24"
    }
}
