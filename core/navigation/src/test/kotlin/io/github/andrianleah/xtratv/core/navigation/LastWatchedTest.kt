package io.github.andrianleah.xtratv.core.navigation

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LastWatchedTest {
    private fun streams(vararg logins: String) = logins.map { LiveStream(it, it, it, null, "title", "cat", 10, null, null) }

    /** An entry holds its saved state once the app shows. */
    private val app = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    /** The player tells the list under it, which keeps the last one told. */
    @Test
    fun theListKnowsTheStreamThePlayerShowedLast() {
        val controller = NavHostController(ApplicationProvider.getApplicationContext<Context>()).apply {
            setLifecycleOwner(app)
            setViewModelStore(ViewModelStore())
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(FollowingRoute) {
                composable<FollowingRoute> {}
                composable<PlayerRoute> {}
            }
        }
        val list = checkNotNull(controller.currentBackStackEntry)
        assertNull(list.lastWatched.value)

        controller.navigate(PlayerRoute("a"))
        controller.previousBackStackEntry?.watching("a")
        controller.previousBackStackEntry?.watching("c")

        assertEquals("c", list.lastWatched.value)
    }

    @Test
    fun theFocusGoesToTheStreamWatchedLast() {
        assertEquals("c", focusedLogin(streams("a", "b", "c"), lastWatched = "c", lastOpened = "b"))
        assertEquals("b", focusedLogin(streams("a", "b", "c"), lastWatched = null, lastOpened = "b"))
        assertNull(focusedLogin(streams("a", "b", "c"), lastWatched = null, lastOpened = null))
    }

    /** A raid led to a channel the list does not have. */
    @Test
    fun watchedLastButNotInTheListItGoesToTheOneOpened() {
        assertEquals("b", focusedLogin(streams("a", "b", "c"), lastWatched = "raided", lastOpened = "b"))
    }
}
