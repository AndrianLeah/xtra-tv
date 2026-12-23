package io.github.andrianleah.xtratv.feature.player

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.toRoute
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.navigation.ChannelRoute
import io.github.andrianleah.xtratv.core.navigation.ClipRoute
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import io.github.andrianleah.xtratv.core.navigation.lastWatched
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Where the player's screens lead, on a real back stack: the app's own destinations over a list and a channel's page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerEntryTest {
    private val controller = NavHostController(ApplicationProvider.getApplicationContext<Context>()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        setViewModelStore(ViewModelStore())
        graph = createGraph(FollowingRoute) {
            composable<FollowingRoute> {}
            composable<ChannelRoute> {}
            with(PlayerEntry) { register(this@apply) }
        }
    }
    private val top get() = checkNotNull(controller.currentBackStackEntry)
    private val screen get() = controller.currentDestination?.route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')

    /** What the player's screen on top may do. */
    private fun nav() = PlayerNav(controller, top)

    /** The arrows and a raid put the next stream in this one's place, and the list focuses the one watched last. */
    @Test
    fun backAfterTwoZapsIsTheListOnTheLastStream() {
        val list = top
        controller.navigate(PlayerRoute("luna"))
        nav().watching("luna")
        nav().zap(PlayerRoute("mia", zap = "x", arrivedFrom = "Next"))
        nav().watching("mia")
        nav().zap(PlayerRoute("kairo", zap = "x", arrivedFrom = "Next"))
        nav().watching("kairo")
        assertEquals("kairo", top.toRoute<PlayerRoute>().login)

        nav().leave()
        assertEquals(list, top)
        assertEquals("kairo", list.lastWatched.value)
    }

    /** From the player the channel's page opens over it, and Back returns to the same stream. */
    @Test
    fun channelFromInfoOpensThePageAndBackReturns() {
        for (route in listOf(PlayerRoute("luna"), VodRoute("1", "luna"), ClipRoute("slug", "luna"))) {
            controller.navigate(route)
            val video = top
            nav().channel("luna", fromChannel = false)
            assertEquals("ChannelRoute", screen)
            assertEquals("luna", top.toRoute<ChannelRoute>().login)
            controller.popBackStack()
            assertEquals(video, top)
            controller.popBackStack()
        }
    }

    /** Opened from that channel's page, Channel from Info goes back to it: never two of them in the stack. */
    @Test
    fun channelFromInfoGoesBackWhenOpenedFromThatChannel() {
        controller.navigate(ChannelRoute("luna"))
        val page = top
        controller.navigate(VodRoute("1", "luna", fromChannel = true))
        nav().channel("luna", fromChannel = true)
        assertEquals(page, top)
    }

    /** A stream opened from a channel's page over another player: a zap leaves the page, and the first player, where they are. */
    @Test
    fun aZapReplacesOnlyTheStreamOnTop() {
        controller.navigate(PlayerRoute("luna"))
        controller.navigate(ChannelRoute("luna"))
        val page = top
        controller.navigate(PlayerRoute("luna", fromChannel = true))
        nav().zap(PlayerRoute("mia"))
        nav().leave()
        assertEquals(page, top)
        controller.popBackStack()
        assertEquals("luna", top.toRoute<PlayerRoute>().login)
    }

    /** Only the channel's page says it opened the video; a raid or an arrow builds its route with the default, as the channel changed. */
    @Test
    fun aRouteSaysItComesFromTheChannelOnlyWhenTold() {
        assertEquals(listOf(false, false, false), listOf(VodRoute("1", "luna").fromChannel, ClipRoute("slug", "luna").fromChannel, PlayerRoute("mia", zap = "x", arrivedFrom = "Next").fromChannel))
    }
}
