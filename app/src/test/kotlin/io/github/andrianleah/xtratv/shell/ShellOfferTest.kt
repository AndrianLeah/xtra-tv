package io.github.andrianleah.xtratv.shell

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.andrianleah.xtratv.core.navigation.AppStartScope
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.UpdateRoute
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ShellOfferTest {
    @get:Rule val compose = createComposeRule()

    private object Following : FeatureEntry {
        override val topNavItem = TopNavItem(FollowingRoute, label = 1, icon = 0, order = 0)
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<FollowingRoute> { Text("following") }
        }
    }

    private object Player : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<PlayerRoute> { Button(onClick = { navController.popBackStack() }) { Text("close stream") } }
        }
    }

    private class Offering : FeatureEntry {
        var starts = 0
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<UpdateRoute> { Text("offer") }
        }
        override suspend fun AppStartScope.onAppStart() {
            starts++
            offer(UpdateRoute)
        }
    }

    @Test
    fun offerShowsOnATopLevelScreen() {
        val offering = Offering()
        compose.setContent { Shell(setOf(Following, Player, offering), start = FollowingRoute) }
        compose.waitForIdle()
        compose.onNodeWithText("offer").assertExists()
        assertEquals(1, offering.starts)
    }

    /** Review Focus 5: an update found while a stream plays waits; it shows once the stream is closed. */
    @Test
    fun offerWaitsForATopLevelScreen() {
        compose.setContent { Shell(setOf(Following, Player, Offering()), start = FollowingRoute, initialRoute = PlayerRoute("luna")) }
        compose.waitForIdle()
        compose.onNodeWithText("close stream").assertExists()
        compose.onNodeWithText("offer").assertDoesNotExist()

        compose.onNodeWithText("close stream").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("offer").assertExists()
    }

    @Test
    fun entriesRunOnAppStartOnce() {
        val offering = Offering()
        compose.setContent { Shell(setOf(Following, Player, offering), start = FollowingRoute, initialRoute = PlayerRoute("luna")) }
        compose.waitForIdle()
        compose.onNodeWithText("close stream").performClick()
        compose.waitForIdle()
        assertEquals(1, offering.starts)
    }

    private object Who : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<WhoRoute> {
                val topLevel = LocalTopNav.current.routes
                Button(onClick = { navController.startOver(FollowingRoute, topLevel) }) { Text("choose") }
            }
        }
    }

    /** Plan 8: the update offer comes after the choice of who is watching, never on top of it. */
    @Test
    fun theOfferWaitsForWhoIsWatching() {
        compose.setContent { Shell(setOf(Following, Who, Offering()), start = WhoRoute(auto = true)) }
        compose.waitForIdle()
        compose.onNodeWithText("choose").assertExists()
        compose.onNodeWithText("offer").assertDoesNotExist()

        compose.onNodeWithText("choose").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("offer").assertExists()
    }

    /** "Later" said in Settings while the offer waited behind a stream: it does not come up all the same. */
    @Test
    fun anOfferNoLongerWantedNeverShows() {
        var wanted = true
        val offering = object : FeatureEntry {
            override fun NavGraphBuilder.register(navController: NavController) {
                composable<UpdateRoute> { Text("offer") }
            }
            override suspend fun AppStartScope.onAppStart() = offer(UpdateRoute, wanted = { wanted })
        }
        compose.setContent { Shell(setOf(Following, Player, offering), start = FollowingRoute, initialRoute = PlayerRoute("luna")) }
        compose.waitForIdle()
        wanted = false
        compose.onNodeWithText("close stream").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("following").assertExists()
        compose.onNodeWithText("offer").assertDoesNotExist()
    }
}
