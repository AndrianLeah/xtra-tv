package io.github.andrianleah.xtratv.shell

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import io.github.andrianleah.xtratv.core.navigation.AppStartScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.TopNav
import io.github.andrianleah.xtratv.core.navigation.TopNavItem

fun topNavigation(entries: Set<FeatureEntry>): List<TopNavItem> = entries.mapNotNull { it.topNavItem }.sortedBy { it.order }

fun startRoute(signedIn: Boolean): Any = if (signedIn) FollowingRoute else SignInRoute()

/** The app: one `NavHost` built from every registered feature. [initialRoute] opens on top of the start route. */
@Composable
fun Shell(entries: Set<FeatureEntry>, signedIn: Boolean, initialRoute: Any? = null) {
    val navController = rememberNavController()
    val start = remember { startRoute(signedIn) }
    val topNav = remember(entries) {
        TopNav(topNavigation(entries)) { route ->
            navController.navigate(route) {
                popUpTo(start) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    CompositionLocalProvider(LocalTopNav provides topNav) {
        NavHost(navController = navController, startDestination = start) {
            entries.forEach { entry -> with(entry) { register(navController) } }
        }
    }
    val startScope = remember(navController, start, topNav) {
        object : AppStartScope {
            override suspend fun offer(route: Any) {
                navController.currentBackStackEntryFlow.first { isTopLevel(it.destination, start, topNav.items) }
                navController.navigate(route) { launchSingleTop = true }
            }
        }
    }
    // The initial route first, so an offer made at start sees where the user really is.
    LaunchedEffect(Unit) {
        if (initialRoute != null) navController.navigate(initialRoute)
        entries.forEach { entry -> launch { with(entry) { startScope.onAppStart() } } }
    }
}

/** The start screen or a screen of the top navigation: where an offer may show. */
fun isTopLevel(destination: NavDestination, start: Any, items: List<TopNavItem>): Boolean =
    destination.hasRoute(start::class) || items.any { destination.hasRoute(it.route::class) }
