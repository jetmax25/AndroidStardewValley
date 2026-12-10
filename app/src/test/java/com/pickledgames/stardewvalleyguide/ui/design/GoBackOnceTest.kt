package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-543: [rememberGoBackOnce], the go-back half of [rememberToggleThenGoBack]. The returned function calls its
 * `onBack` once per visit, and not at all while the screen's lifecycle is below `RESUMED`. An Android-only guard (iOS
 * pops once by construction); no iOS test to port.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class GoBackOnceTest {

    @get:Rule
    val compose = createComposeRule()

    private var wentBack = 0

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    /** The returned function, composed under [owner]'s lifecycle in [state]. */
    private fun goBackOnce(state: Lifecycle.State, owner: TestOwner = TestOwner()): () -> Unit {
        owner.registry.currentState = state
        lateinit var goBack: () -> Unit
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                goBack = rememberGoBackOnce { wentBack++ }
            }
        }
        compose.waitForIdle()
        return goBack
    }

    @Test
    fun aSecondCall_doesNothing() {
        val goBack = goBackOnce(Lifecycle.State.RESUMED)

        compose.runOnIdle { goBack() }
        compose.runOnIdle { goBack() }

        assertEquals("onBack ran once for two calls", 1, wentBack)
    }

    @Test
    fun aCallBelowResumed_doesNothing() {
        val goBack = goBackOnce(Lifecycle.State.STARTED)

        compose.runOnIdle { goBack() }
        compose.runOnIdle { goBack() }

        assertEquals("onBack never ran while STARTED", 0, wentBack)
    }

    /**
     * PR #312 review: a call dropped below `RESUMED` does not use up the visit, and the lifecycle is read at each call
     * (not once at composition): the first call after the page resumes goes back.
     */
    @Test
    fun aCallDroppedBelowResumed_leavesTheVisitForTheFirstCallOnceResumed() {
        val owner = TestOwner()
        val goBack = goBackOnce(Lifecycle.State.STARTED, owner)

        compose.runOnIdle { goBack() }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.runOnIdle { goBack() }

        assertEquals("the call once resumed went back", 1, wentBack)
    }
}
