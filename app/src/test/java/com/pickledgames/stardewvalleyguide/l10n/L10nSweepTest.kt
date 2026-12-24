package com.pickledgames.stardewvalleyguide.l10n

import android.app.Application
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The harness itself (ASV-660): it passes a translated screen and fails each way a screen can stay English. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class L10nSweepTest {

    @get:Rule
    val reset = L10nReset()

    @get:Rule
    val compose = createComposeRule()

    private val sweep by lazy { L10nSweep(compose, "component", seeded = listOf("Sunny")) }

    private fun fails(part: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        val failure = assertThrows(AssertionError::class.java) { sweep.screen(content = content) }
        assertTrue(failure.message, part in failure.message.orEmpty())
    }

    @Test
    fun aTranslatedScreenPasses() {
        sweep.screen {
            Column {
                Text(tr("Unlock Pro"))
                // Guide data and seeded names are not translated.
                Text("Parsnip · Sunny, 6/10")
                Box(
                    Modifier.size(10.dp).semantics {
                        contentDescription = tr("Shared")
                        stateDescription = tr("%@ of %@", 1, 2)
                        customActions = listOf(CustomAccessibilityAction(tr("Mark done")) { true })
                    },
                )
            }
        }
    }

    /** Material 3 names its dialogs and sheets itself; a translated one passes. */
    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun theLibrarysOwnDialogAndSheetWordsPass() {
        sweep.screen {
            Text(tr("Shared"))
            AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Text(tr("Shared")) })
        }
        sweep.screen {
            ModalBottomSheet(onDismissRequest = {}) { Text(tr("Shared")) }
        }
    }

    /** These titles are guide data too, and still the app's own words. */
    @Test
    fun anEnglishTitleThatIsAlsoGuideDataFails() {
        fails("Quests") { Text("Quests") }
        fails("Community Center") { Text("Community Center") }
    }

    /** A sprite's name is in the guide data, but no screen draws it. */
    @Test
    fun aGuideDataMetadataValueFails() = fails("Chipped_Amphora") { Text("Chipped_Amphora") }

    /** Only the translation's own words are marked, so an argument left in English shows. */
    @Test
    fun anUntranslatedArgumentFails() = fails("Left in English") { Text(tr("%@ of %@", "Left in English", 2)) }

    @Test
    fun aLiteralTextFails() = fails("Unlock Pro") { Text("Unlock Pro") }

    @Test
    fun aLiteralSpokenWordFails() = fails("Spoken only") {
        Box(Modifier.size(10.dp).semantics { contentDescription = "Spoken only" })
    }

    @Test
    fun aLiteralActionLabelFails() = fails("Spoken only") {
        Box(Modifier.size(10.dp).semantics { customActions = listOf(CustomAccessibilityAction("Spoken only") { true }) })
    }

    /** What `clearAndSetSemantics` hides from TalkBack is still drawn, so it is still checked. */
    @Test
    fun aLiteralUnderClearedSemanticsFails() = fails("Drawn only") {
        Box(Modifier.clearAndSetSemantics { contentDescription = tr("Shared") }) { Text("Drawn only") }
    }

    @Test
    fun aLiteralInADialogFails() = fails("In a dialog") {
        Text(tr("Shared"))
        AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Text("In a dialog") })
    }

    /** Translated in pseudo but with no German: the third pass reports the key. */
    @Test
    fun aKeyWithNoTranslationFails() = fails("Not in any catalog") { Text(tr("Not in any catalog")) }

    @Test
    fun aScreenWithNothingOnItFails() = fails("vacuously") { Box(Modifier.size(10.dp)) }
}
