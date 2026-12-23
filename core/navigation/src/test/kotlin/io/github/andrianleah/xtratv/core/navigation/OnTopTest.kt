package io.github.andrianleah.xtratv.core.navigation

import android.content.Context
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A screen that is leaving still has the focus for a moment: a second press must not reach the one under it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnTopTest {
    private val controller = NavHostController(ApplicationProvider.getApplicationContext<Context>()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(FollowingRoute) {
            composable<FollowingRoute> {}
            composable<PlayerRoute> {}
            composable<ChannelRoute> {}
        }
    }
    private val top get() = checkNotNull(controller.currentBackStackEntry)
    private val screen get() = controller.currentDestination?.route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')

    @Test
    fun aSecondBackLeavesTheListAlone() {
        controller.navigate(PlayerRoute("luna"))
        val player = top
        controller.leave(player)
        assertEquals("FollowingRoute", screen)
        controller.leave(player)
        assertEquals("FollowingRoute", screen)
    }

    @Test
    fun aSecondPressOpensNothingMore() {
        val list = top
        controller.open(list, PlayerRoute("luna"))
        controller.open(list, ChannelRoute("luna"))
        assertEquals("PlayerRoute", screen)
        controller.leave(top)
        assertEquals("FollowingRoute", screen)
    }

    /** The same screen twice in the stack: only the one on top answers. */
    @Test
    fun aCoveredScreenOpensAndClosesNothing() {
        controller.navigate(PlayerRoute("luna"))
        val covered = top
        controller.navigate(ChannelRoute("luna"))
        controller.leave(covered)
        controller.open(covered, FollowingRoute)
        assertEquals("ChannelRoute", screen)
    }
}
