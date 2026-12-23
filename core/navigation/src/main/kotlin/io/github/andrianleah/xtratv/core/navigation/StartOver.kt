package io.github.andrianleah.xtratv.core.navigation

import androidx.navigation.NavController

/**
 * Opens [route] with nothing behind it and no tab saved from before (Plan 8: a person was chosen, so nothing of the
 * previous person stays on screen, behind it, or in a tab the top navigation would restore).
 */
fun NavController.startOver(route: Route, topLevel: List<Route>) {
    topLevel.forEach { clearBackStack(it) }
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
