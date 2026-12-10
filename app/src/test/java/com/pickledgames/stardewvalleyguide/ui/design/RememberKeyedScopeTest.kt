package com.pickledgames.stardewvalleyguide.ui.design

import android.app.Application
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-537 (BACKLOG 13.4.1): [rememberKeyedScope] gives one scope per value of its keys, cancelled when the keys change
 * and when the content leaves the composition, so a model built in `remember(source)` on it stops with its source.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RememberKeyedScopeTest {

    @get:Rule
    val compose = createComposeRule()

    private var key by mutableStateOf(1)
    private var shown by mutableStateOf(true)

    /** Each distinct scope the content was handed, in order. */
    private val scopes = CopyOnWriteArrayList<CoroutineScope>()

    private fun host() {
        compose.setContent {
            if (shown) {
                val scope = rememberKeyedScope(key)
                SideEffect { if (scopes.lastOrNull() !== scope) scopes += scope }
            }
        }
        settleUntil { scopes.size == 1 && scopes[0].isActive }
    }

    /** Recomposes (the frame a state write asks for), then checks [condition], until it holds or [TIMEOUT] passes. */
    private fun settleUntil(condition: () -> Boolean) = compose.waitUntil(TIMEOUT) {
        compose.waitForIdle()
        condition()
    }

    private fun changeKey() {
        compose.runOnIdle { key = 2 }
        settleUntil { scopes.size == 2 && !scopes[0].isActive && scopes[1].isActive }
    }

    @Test
    fun aKeyChange_cancelsTheOldScope() {
        host()
        val first = scopes.single()
        assertTrue("the first key's scope is not active", first.isActive)

        changeKey()

        assertEquals("a key change kept the old scope", 2, scopes.size)
        assertFalse("the old key's scope is still active", first.isActive)
        assertTrue("the new key's scope is not active", scopes[1].isActive)
    }

    @Test
    fun leavingTheComposition_cancelsTheScope() {
        host()
        changeKey()

        compose.runOnIdle { shown = false }
        settleUntil { scopes.none { it.isActive } }

        assertEquals(2, scopes.size)
        assertFalse("the old key's scope is still active", scopes[0].isActive)
        assertFalse("the scope is still active after the content left", scopes[1].isActive)
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
