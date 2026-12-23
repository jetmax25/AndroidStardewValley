package com.pickledgames.stardewvalleyguide.ui.pro

import android.app.Application
import android.provider.Settings
import androidx.compose.ui.test.IdlingResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.pickledgames.stardewvalleyguide.pro.ProModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtCache
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Pro page's goldens (ASV-602): `pro_free_*` (the price, Purchase and both notes) and `pro_owned_*` ("You have
 * Pro", Restore alone). Animations are off, so the Purchase button's sparkle holds at its start.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h900dp-xhdpi")
class ProScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun stillSparkle() {
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @Test fun free_light() = capture("pro_free_light", pro = false, dark = false)

    @Test fun free_dark() = capture("pro_free_dark", pro = false, dark = true)

    @Test fun owned_light() = capture("pro_owned_light", pro = true, dark = false)

    @Test fun owned_dark() = capture("pro_owned_dark", pro = true, dark = true)

    private fun capture(name: String, pro: Boolean, dark: Boolean) {
        val model = ProModel(FakeProPurchases(), MutableStateFlow(pro), CoroutineScope(Dispatchers.Unconfined))
        // The art decodes off the main thread (StardewArtCache): the shot waits for it.
        compose.registerIdlingResource(artIdle)
        compose.setContent { StardewTheme(darkTheme = dark, language = "en") { ProScreen(model, onPurchase = {}) } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private companion object {
        val artIdle = object : IdlingResource {
            override val isIdleNow: Boolean get() = StardewArtCache.isIdle
        }
    }
}
