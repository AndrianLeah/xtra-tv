package io.github.andrianleah.xtratv.feature.following

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Following's way out when Twitch refuses the sign-in, on a real back stack. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FollowingEntryTest {
    private val controller = NavHostController(ApplicationProvider.getApplicationContext<Context>()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        setViewModelStore(ViewModelStore())
        graph = createGraph(FollowingRoute) {
            with(FollowingEntry) { register(this@apply) }
            composable<PlayerRoute> {}
            composable<SignInRoute> {}
        }
    }
    private val top get() = checkNotNull(controller.currentBackStackEntry)
    private val screen get() = controller.currentDestination?.route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')

    @Test
    fun aRefusedSignInLeavesNothingBehind() {
        controller.signInAgain(top)
        assertEquals("SignInRoute", screen)
        assertEquals(null, controller.previousBackStackEntry)
    }

    /** Covered by a stream just opened, Following waits: the stream is not closed for it. */
    @Test
    fun underAStreamItWaits() {
        val following = top
        controller.navigate(PlayerRoute("luna"))
        controller.signInAgain(following)
        assertEquals("PlayerRoute", screen)
    }
}
