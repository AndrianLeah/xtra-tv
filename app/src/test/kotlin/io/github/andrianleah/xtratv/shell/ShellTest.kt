package io.github.andrianleah.xtratv.shell

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ShellTest {
    private fun entry(item: TopNavItem?) = object : FeatureEntry {
        override val topNavItem: TopNavItem? = item
        override fun NavGraphBuilder.register(navController: NavController) = Unit
    }

    @Test
    fun topNavigationSortsByOrderAndSkipsEntriesWithoutItem() {
        val second = TopNavItem(PlayerRoute("x"), label = 22, icon = 0, order = 2)
        val first = TopNavItem(FollowingRoute, label = 11, icon = 0, order = 1)

        val items = topNavigation(setOf(entry(second), entry(null), entry(first)))

        assertEquals(listOf(11, 22), items.map { it.label })
    }

    @Test
    fun startRouteDependsOnSignIn() {
        assertEquals(FollowingRoute, startRoute(signedIn = true))
        assertEquals(SignInRoute(), startRoute(signedIn = false))
    }
}
