package com.pickledgames.stardewvalleyguide.ui.farm

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmsListModel
import com.pickledgames.stardewvalleyguide.farm.FarmsListRow
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Farms list's and the editor's goldens (ASV-402, decision A4): the list light and dark (`farms_list_{light,dark}`)
 * with three farms in iOS's name order, "Home" current and primary; the editor light and dark (`farm_editor_{light,dark}`) editing
 * "Home", a Four Corners farm. Drawn from fixed rows, with no database. The screens draw no sprite: only the backdrop
 * and the plank's sign, as `QuestsScreenshotTest`'s exact goldens at the same density. Goldens live in
 * `app/src/test/screenshots/`; `./gradlew recordRoborazziDebug` rewrites them. Exact on every platform: no threshold.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp-xhdpi")
class FarmsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @After
    fun waitForArt() {
        compose.waitUntil(TIMEOUT) { StardewArtCache.isIdle }
    }

    @Test fun list_light() = capture("farms_list_light", dark = false, waitFor = "Home Farm, Standard Farm · Current") { list() }

    @Test fun list_dark() = capture("farms_list_dark", dark = true, waitFor = "Home Farm, Standard Farm · Current") { list() }

    @Test fun editor_light() = editor("farm_editor_light", dark = false)

    @Test fun editor_dark() = editor("farm_editor_dark", dark = true)

    private fun editor(name: String, dark: Boolean) = capture(name, dark, waitFor = "Farm type: Four Corners") {
        FarmEditorContent(
            farmId = HOME,
            editing = row(HOME, "Home", FarmType.FourCorners, isCurrent = true, canDelete = false),
            loaded = true,
            onCancel = {},
            onSubmit = { _, _ -> },
        )
    }

    @Composable
    private fun list() = FarmsContent(
        rows = listOf(
            row(3, "Beach", FarmType.Beach, isCurrent = false, canDelete = true),
            row(HOME, "Home", FarmType.Standard, isCurrent = true, canDelete = false),
            row(2, "Riverside", FarmType.Riverland, isCurrent = false, canDelete = true),
        ),
        onAdd = {},
        onEdit = {},
        onSwitch = {},
        onDelete = {},
    )

    private fun row(id: Long, name: String, type: FarmType, isCurrent: Boolean, canDelete: Boolean) = FarmsListRow(
        id = id,
        name = name,
        type = type,
        title = farmDisplayName(name),
        typeLine = FarmsListModel.typeLine(type, isCurrent),
        isCurrent = isCurrent,
        canDelete = canDelete,
    )

    private fun capture(name: String, dark: Boolean, waitFor: String, content: @Composable () -> Unit) {
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = "en") { content() }
        }
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasContentDescription(waitFor)).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val HOME = 1L

        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
