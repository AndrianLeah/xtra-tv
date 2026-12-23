package io.github.andrianleah.xtratv.feature.settings

import android.content.Context
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.UpdateRoute
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Where a settings action goes: from Settings only, and at a sign-out with nothing left behind. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NavActionsTest {
    private val controller = NavHostController(ApplicationProvider.getApplicationContext<Context>()).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(FollowingRoute) {
            composable<FollowingRoute> {}
            composable<SettingsRoute> {}
            composable<UpdateRoute> {}
            composable<SignInRoute> {}
        }
        navigate(SettingsRoute)
    }
    private val actions = NavActions(controller, checkNotNull(controller.currentBackStackEntry), listOf(FollowingRoute, SettingsRoute))
    private val screen get() = controller.currentDestination?.route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')

    /** "Check for updates" pressed twice: both checks end, and one offer opens. */
    @Test
    fun twoPressesOpenOneScreen() {
        actions.navigate(UpdateRoute, clearBackStack = false)
        actions.navigate(UpdateRoute, clearBackStack = false)
        assertEquals("UpdateRoute", screen)
        controller.popBackStack()
        assertEquals("SettingsRoute", screen)
    }

    @Test
    fun aSignOutLeavesNothingBehind() {
        actions.navigate(SignInRoute(), clearBackStack = true)
        assertEquals("SignInRoute", screen)
        assertEquals(false, controller.popBackStack())
    }
}
