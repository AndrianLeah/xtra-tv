package io.github.andrianleah.xtratv.shell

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

fun startRoute(signedIn: Boolean): Any = if (signedIn) FollowingRoute else SignInRoute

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
    if (initialRoute != null) LaunchedEffect(initialRoute) { navController.navigate(initialRoute) }
}
