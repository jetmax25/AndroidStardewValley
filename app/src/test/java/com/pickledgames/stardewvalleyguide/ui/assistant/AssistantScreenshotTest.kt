package com.pickledgames.stardewvalleyguide.ui.assistant

import android.app.Application
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.SavedStateHandle
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.assistant.AssistantCitation
import com.pickledgames.stardewvalleyguide.assistant.AssistantReplyPayload
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The chat's goldens (ASV-682, iOS `AssistantChatStyleTests`): a reply, the user's message and an error differ. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AssistantScreenshotTest {
    @get:Rule(order = 0) val reset = L10nReset()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun chat_light() = capture(dark = false, "assistant_chat_light")

    @Test fun chat_dark() = capture(dark = true, "assistant_chat_dark")

    @Test
    @Config(qualifiers = "de-w360dp-h800dp-xhdpi", fontScale = 2f)
    fun chat_german_largeText() {
        L10nTestAssets.use("de")
        capture(dark = false, "assistant_chat_de_large", language = "de")
    }

    private fun capture(dark: Boolean, name: String, language: String = "en") {
        var fail = false
        val engine = FakeAssistantEngine {
            if (fail) error("broken")
            AssistantReplyPayload(
                "Abigail loves: Amethyst, Pumpkin.",
                citations = listOf("Villager gifts", "Abigail", "Friendship").map { AssistantCitation(it, it, "p") },
                links = listOf(abigailLink),
            )
        }
        val model = AssistantViewModel(SavedStateHandle())
        compose.registerIdlingResource(artIdle)
        compose.setContent {
            StardewTheme(darkTheme = dark, language = language) {
                AssistantScreen(model, engine, {}, {}, announce = { _, _ -> })
            }
        }
        model.edit("What does Abigail love?")
        model.send(engine)
        compose.waitForIdle()
        fail = true
        model.edit("And Sam?")
        model.send(engine)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
