package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ASV-166: the tile grid's tap, long-press menu and TalkBack actions, and the column rule of iOS
 * `StardewTileColumns` (`Packages/CoreUI/Sources/CoreUI/Components/StardewTiles.swift` at
 * `034ccf35`, lines 102-194: at most three columns, the most at which every caption's widest word
 * fits its tile).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class StardewTileGridTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun waitForArt() {
        compose.registerIdlingResource(object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        })
    }

    private var taps = 0
    private var gave = 0
    private var limit = 0

    private fun parsnip() = StardewTileItem(
        StardewTileForm.Name("Parsnip", "Parsnip"),
        onClick = { taps++ },
        menuActions = listOf(
            StardewTileMenuAction("Gave as gift today", onClick = { gave++ }),
            StardewTileMenuAction("Gift limit reached", enabled = false, onClick = { limit++ }),
        ),
    )

    private fun showGrid() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewTileGrid(listOf(StardewTileSection(listOf(parsnip(), StardewTileItem(StardewTileForm.Name("Bream", "Bream"))))))
            }
        }
    }

    @Test
    fun tapFiresTheTileAction() {
        showGrid()
        compose.onNodeWithContentDescription("Parsnip").performClick()
        assertEquals(1, taps)
        assertEquals(0, gave)
    }

    @Test
    fun longPressShowsTheMenu_andAnEnabledEntryFiresAndCloses() {
        showGrid()
        compose.onNodeWithText("Gave as gift today").assertDoesNotExist()
        compose.onNodeWithContentDescription("Parsnip").performTouchInput { longClick() }
        compose.onNodeWithText("Gave as gift today").assertExists()
        compose.onNodeWithText("Gift limit reached").assertExists()
        assertEquals("a long press is not a tap", 0, taps)

        compose.onNodeWithText("Gave as gift today").performClick()
        assertEquals(1, gave)
        compose.onNodeWithText("Gave as gift today").assertDoesNotExist()
    }

    @Test
    fun aDisabledEntryShowsDimmed_andDoesNotFire() {
        showGrid()
        compose.onNodeWithContentDescription("Parsnip").performTouchInput { longClick() }
        compose.onNodeWithText("Gift limit reached").assertIsNotEnabled().performClick()
        assertEquals(0, limit)
        compose.onNodeWithText("Gift limit reached").assertExists()
    }

    @Test
    fun talkBackHearsTheTile_withOnlyTheEnabledEntriesAsActions() {
        showGrid()
        val parsnip = compose.onNodeWithContentDescription("Parsnip").fetchSemanticsNode().config
        assertEquals(listOf("Gave as gift today"), parsnip.getOrNull(SemanticsActions.CustomActions)?.map { it.label })
        assertEquals(androidx.compose.ui.semantics.Role.Button, parsnip.getOrNull(SemanticsProperties.Role))
        val bream = compose.onNodeWithContentDescription("Bream").fetchSemanticsNode().config
        assertNull("an inert tile is no button", bream.getOrNull(SemanticsProperties.Role))
        assertNull(bream.getOrNull(SemanticsActions.OnClick))
    }

    // ASV-349: the villager composite (iOS UIKit `.villager` with no gifts, `StardewTiles.swift:517-537`).

    @Test
    fun villagerComposite_isOneTaggedButtonNamedByTheVillager_itsNameAndArtHidden() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewTileRow(
                    listOf(
                        StardewTileItem(
                            StardewTileForm.VillagerComposite("George", "Villager_George", 300f / 152f),
                            onClick = { taps++ },
                            testTag = "composite",
                        ),
                    ),
                    columns = 1,
                    modifier = Modifier.requiredWidth(126.dp),
                )
            }
        }
        val node = compose.onNodeWithContentDescription("George").fetchSemanticsNode()
        assertEquals("composite", node.config.getOrNull(SemanticsProperties.TestTag))
        assertEquals(androidx.compose.ui.semantics.Role.Button, node.config.getOrNull(SemanticsProperties.Role))
        assertNull("no count to read", node.config.getOrNull(SemanticsProperties.StateDescription))
        assertEquals("the name and art are one stop", 0, node.children.size)
        compose.onNodeWithText("George").assertDoesNotExist()
        compose.onNodeWithTag("composite").performClick()
        assertEquals(1, taps)
        // The art fills the width at its own aspect, under the name: 126 dp wide, 126 / (300 / 152) = 63.84 dp tall.
        val height = compose.onNodeWithTag("composite").getBoundsInRoot().let { it.bottom - it.top }
        assertTrue("the name sits above the art, no taller: $height", height > 126.dp / (300f / 152f) && height < 126.dp)
    }

    @Test
    fun villagerComposite_usesTheVillagerTileFont_andTheWholeTileWidthForItsName() {
        val form = StardewTileForm.VillagerComposite("George", null)
        assertEquals(StardewTextRole.VillagerTileName, form.nameRole)
        assertEquals(0.dp, StardewTileColumns.textInset(form, nameSprite))
        assertNull(form.spokenValue)
        assertEquals("iOS's aspect without a picture: half as tall as wide", 2f, form.aspect)
    }

    // ASV-449 (BACKLOG 11.7.2): the composite's aspect guard, its slack below the art, and rows keyed by the tiles' ids.

    @Test
    fun villagerComposite_aZeroNegativeOrNonFiniteAspect_drawsAtTheDefault() {
        var aspect by mutableStateOf(StardewTileForm.VillagerComposite.DEFAULT_ASPECT)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewTileRow(
                    listOf(StardewTileItem(StardewTileForm.VillagerComposite("George", null, aspect), testTag = "composite")),
                    columns = 1,
                    modifier = Modifier.requiredWidth(126.dp),
                )
            }
        }
        fun height(): Dp = compose.onNodeWithTag("composite").getBoundsInRoot().let { it.bottom - it.top }
        val atDefault = height()
        for (bad in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) {
            compose.runOnIdle { aspect = bad }
            assertEquals("aspect $bad draws at the default", atDefault, height())
        }
        compose.runOnIdle { aspect = 4f }
        assertTrue("a good aspect is kept", height() < atDefault)
    }

    @Test
    fun villagerComposite_inATallerRow_theArtStaysAtTheBottom_andTheNameCentresInTheSlack() {
        var sibling by mutableStateOf("Abigail")
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                Box(Modifier.background(Color.White)) {
                    StardewTileRow(
                        listOf(
                            StardewTileItem(StardewTileForm.VillagerComposite("George", "Villager_George", 300f / 152f), testTag = "george"),
                            StardewTileItem(StardewTileForm.VillagerComposite(sibling, "Villager_Abigail", 300f / 152f)),
                        ),
                        columns = 2,
                        modifier = Modifier.requiredWidth(260.dp),
                    )
                }
            }
        }
        fun pixels(): Pair<Int, IntArray> {
            compose.waitForIdle()
            val image = compose.onNodeWithTag("george").captureToImage()
            val buffer = IntArray(image.width * image.height)
            image.readPixels(buffer)
            return image.width to buffer
        }
        val (width, alone) = pixels()
        compose.runOnIdle { sibling = "Abigail of the very long name that wraps onto many lines" }
        val (tallWidth, inTallRow) = pixels()
        assertEquals(width, tallWidth)
        fun rows(pixels: IntArray, from: Int, to: Int) = pixels.copyOfRange(from * width, to * width)
        val aloneRows = alone.size / width
        val tallRows = inTallRow.size / width
        val slack = tallRows - aloneRows
        assertTrue("the sibling's name makes the row taller", slack > 0)
        // iOS (`StardewTiles.swift:524, 536, 587-594` at `034ccf35`): the art's frame is pinned to the tile's bottom
        // at the art's own height, and the name label stretches from the top down to it, its text centred
        // vertically; the row is `.fill`, so every tile takes the tallest one's height.
        val art = (width / (300f / 152f)).roundToInt()
        val hairline = with(compose.density) { StardewTileMetric.hairline.roundToPx() }
        assertTrue(
            "the art keeps its place at the tile's bottom",
            rows(alone, aloneRows - art, aloneRows).contentEquals(rows(inTallRow, tallRows - art, tallRows)),
        )
        val name = aloneRows - art - hairline
        val centred = listOf(slack / 2, (slack + 1) / 2).any { offset ->
            rows(alone, 0, name).contentEquals(rows(inTallRow, offset, offset + name))
        }
        assertTrue("the name is centred in the slack above the art", centred)
    }

    @Test
    fun rowsAreKeyedByTheTilesIds_soAReorderKeepsEachTilesState() {
        fun tile(name: String) = StardewTileItem(
            StardewTileForm.Name(name, name),
            menuActions = listOf(StardewTileMenuAction("$name action", onClick = {})),
            key = name,
        )
        var order by mutableStateOf(listOf(tile("Parsnip"), tile("Bream")))
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                LazyColumn { stardewTileItems(listOf(StardewTileSection(order)), columns = 1) }
            }
        }
        // The open menu is state of Parsnip's tile: keyed by id, it moves with Parsnip; keyed by position, it would
        // stay in the first row and show Bream's entries.
        compose.onNodeWithContentDescription("Parsnip").performTouchInput { longClick() }
        compose.onNodeWithText("Parsnip action").assertExists()
        compose.runOnIdle { order = order.reversed() }
        compose.waitForIdle()
        compose.onNodeWithText("Parsnip action").assertExists()
        compose.onNodeWithText("Bream action").assertDoesNotExist()
    }

    @Test
    fun keysThatRepeatOrHoldTheSeparator_fallBackToPositionKeys() {
        fun tile(key: String) = StardewTileItem(StardewTileForm.Name("Parsnip", "Parsnip"), key = key)
        // Repeated ids; and ids whose joins collide ("a|b" + "c" and "a" + "b|c" both join to "a|b|c").
        val repeated = StardewTileSection(listOf(tile("x"), tile("x")))
        val separator = StardewTileSection(listOf(tile("a|b"), tile("c"), tile("a"), tile("b|c")))
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                LazyColumn {
                    stardewTileItems(listOf(repeated), columns = 1, keyPrefix = "one")
                    stardewTileItems(listOf(separator), columns = 2, keyPrefix = "two")
                }
            }
        }
        assertEquals(6, compose.onAllNodesWithContentDescription("Parsnip").fetchSemanticsNodes().size)
    }

    @Test
    fun rowsWithoutKeys_stillDraw() {
        // No caller key: the row keeps its position key, so two equal tiles never clash.
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                LazyColumn { stardewTileItems(listOf(StardewTileSection(listOf(parsnip(), parsnip()))), columns = 1) }
            }
        }
        assertEquals(2, compose.onAllNodesWithContentDescription("Parsnip").fetchSemanticsNodes().size)
    }

    // Columns: the rule, then real captions measured at 360 dp.

    private val nameSprite = StardewNamedSize.Tile.nameSprite

    @Test
    fun rule_atMostThree_theMostAtWhichEveryWordFits_elseOne() {
        val forms = listOf(StardewTileForm.Name("A", null), StardewTileForm.Name("B", null))
        val width = 360.dp
        // Row 344, tile at 3 columns (344 - 16) / 3 = 109.33, less the name inset 6 + 2 + 24 + 4 + 6 = 42.
        val three = StardewTileColumns.tileWidth(3, StardewTileColumns.rowWidth(width)) - StardewTileColumns.textInset(forms[0], nameSprite)
        val two = StardewTileColumns.tileWidth(2, StardewTileColumns.rowWidth(width)) - StardewTileColumns.textInset(forms[0], nameSprite)
        fun count(word: Dp) = StardewTileColumns.count(forms, width, nameSprite) { word }
        assertEquals(3, count(10.dp))
        assertEquals(3, count(three))
        assertEquals(2, count(three + 1.dp))
        assertEquals(2, count(two))
        assertEquals(1, count(two + 1.dp))
        // No width yet: the text-size count (three; two from AX1; one from AX3).
        assertEquals(3, StardewTileColumns.count(forms, 0.dp, nameSprite, textGrowth = 1f) { 999.dp })
        assertEquals(2, StardewTileColumns.count(forms, 0.dp, nameSprite, textGrowth = 1.7f) { 999.dp })
        assertEquals(1, StardewTileColumns.count(forms, 0.dp, nameSprite, textGrowth = 2.4f) { 999.dp })
    }

    private fun columnsAt(width: Dp, names: List<String>): Int {
        var columns by mutableIntStateOf(0)
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                columns = rememberStardewTileColumns(names.map { StardewTileForm.Name(it, it) }, width)
            }
        }
        compose.waitForIdle()
        return columns
    }

    @Test
    fun threeColumnsForShortNames_at360dp() {
        assertEquals(3, columnsAt(360.dp, listOf("Parsnip", "Bream", "Leek", "Sap")))
    }

    @Test
    fun twoColumnsWhenAWordDoesNotFitThree_at360dp() {
        // "Cauliflower" is wider than a third of the row less the name inset, narrower than a half.
        assertEquals(2, columnsAt(360.dp, listOf("Parsnip", "Bream", "Cauliflower")))
    }

    @Test
    fun theGridLaysTheTilesInTheCountedColumns() {
        val names = listOf("Parsnip", "Bream", "Leek", "Sap")
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                StardewTileGrid(
                    listOf(StardewTileSection(names.map { StardewTileItem(StardewTileForm.Name(it, it), onClick = {}) })),
                    Modifier.requiredWidth(360.dp),
                )
            }
        }
        val tops = names.map { compose.onNodeWithContentDescription(it).getBoundsInRoot().top }
        assertEquals("three on the first row", 1, tops.take(3).distinct().size)
        assertTrue("the fourth starts the next row", tops[3] > tops[0])
    }

    @Test
    fun itemsEmitIntoAParentLazyList() {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                LazyColumn {
                    item { StardewRow("Above", accessory = StardewRowAccessory.None) }
                    stardewTileItems(
                        listOf(StardewTileSection(listOf(parsnip()), header = StardewPlankForm.Plain("Loves"))),
                        columns = 3,
                    )
                }
            }
        }
        compose.onNodeWithText("Loves", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Parsnip").performClick()
        assertEquals(1, taps)
    }
}
