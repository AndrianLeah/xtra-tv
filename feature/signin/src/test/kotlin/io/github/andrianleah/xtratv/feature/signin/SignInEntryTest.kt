package io.github.andrianleah.xtratv.feature.signin

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.toRoute
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Where Sign in and "Who's watching?" lead, on a real back stack: a person who comes or goes leaves nothing of the last one behind. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SignInEntryTest {
    private val controller = NavHostController(ApplicationProvider.getApplicationContext<Context>()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        setViewModelStore(ViewModelStore())
        graph = createGraph(FollowingRoute) {
            composable<FollowingRoute> {}
            composable<SearchRoute> {}
            with(SignInEntry) { register(this@apply) }
        }
    }
    private val top get() = checkNotNull(controller.currentBackStackEntry)
    private val screen get() = controller.currentDestination?.route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')

    /** What the screen on top may do. */
    private fun nav() = SignInNav(controller, top, listOf(FollowingRoute, SearchRoute))

    /** Whether nothing is behind the screen on top: Back closes the app. */
    private val alone get() = controller.previousBackStackEntry == null

    /** Another person chosen from the top bar's picture: their Following is a new one, and no tab of the last person waits. */
    @Test
    fun choosingAPersonStartsOver() {
        val before = top
        controller.navigate(SearchRoute)
        controller.navigate(WhoRoute())
        nav().enter()
        assertEquals("FollowingRoute", screen)
        assertEquals(true, alone)
        assertEquals(false, before.id == top.id)
    }

    /** Adding a person can be given up: Back returns to who is watching. */
    @Test
    fun addingAPersonCanGoBack() {
        controller.navigate(WhoRoute())
        val who = top
        nav().signIn(SignInRoute(back = true))
        assertEquals("SignInRoute", screen)
        nav().leave()
        assertEquals(who, top)
    }

    /** With nobody on the TV, Sign in is the start screen: nothing to go back to. */
    @Test
    fun theFirstSignInHasNothingBehind() {
        controller.navigate(WhoRoute(auto = true))
        nav().signIn(SignInRoute())
        assertEquals("SignInRoute", screen)
        assertEquals(true, alone)
    }

    /** A person removed from the TV: the start rule runs again, with nothing of theirs behind. */
    @Test
    fun aRemovedPersonLeavesNothingBehind() {
        controller.navigate(SignInRoute(back = true, personId = "1"))
        nav().removed()
        assertEquals(true, top.toRoute<WhoRoute>().auto)
        assertEquals(true, alone)
    }
}
