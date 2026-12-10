package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-547 (BACKLOG 13.1.8): [ShellNavigator.currentRoute] reads a route back as is when a filled value holds `&`. A test
 * `NavHost` of its own (one destination per pattern, so no two patterns compete for a route), as no shell route holds
 * such a value today. Filling the values in before the pattern was normalised turned the value's `&` into `?`
 * (`t/A?B&b=1`, `t/A?B`), recorded in the ticket's close-out.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShellRouteReadBackTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var nav: NavHostController? = null

    /** The pattern the host's one destination is built with; a new pattern builds a new host and controller. */
    private var pattern by mutableStateOf<String?>(null)

    private fun showHost() {
        compose.setContent {
            val current = pattern
            if (current != null) {
                key(current) {
                    val controller = rememberNavController().also { nav = it }
                    NavHost(navController = controller, startDestination = START) {
                        composable(START) { Text(START) }
                        composable(current, arguments = arguments(current)) { Text(current) }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun arguments(pattern: String): List<NamedNavArgument> =
        listOf(navArgument("id") { type = NavType.StringType }) +
            listOf("a", "b").filter { "{$it}" in pattern }.map {
                navArgument(it) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            }

    /** Builds a host on [routePattern], navigates to [route] and reads it back. */
    private fun readBack(routePattern: String, route: String): String? {
        compose.runOnIdle { pattern = routePattern }
        compose.waitForIdle()
        compose.runOnUiThread { checkNotNull(nav).navigate(route) }
        compose.waitForIdle()
        return compose.runOnIdle { ShellNavigator(checkNotNull(nav)).currentRoute() }
    }

    @Test
    fun aValueHoldingAnAmpersand_readsBackAsIs() {
        showHost()
        val id = Uri.encode("A&B")

        assertEquals("`a` null, `b` 1", "t/A&B?b=1", readBack("t/{id}?a={a}&b={b}", "t/$id?b=1"))
        assertEquals("no query segment", "t/A&B", readBack("t/{id}", "t/$id"))
        // A value spelling another argument's placeholder stays as is: every value is filled in one pass.
        assertEquals("a value holding `{b}`", "t/{b}?b=1", readBack("t/{id}?b={b}", "t/${Uri.encode("{b}")}?b=1"))
    }

    private companion object {
        const val START = "start"
    }
}
