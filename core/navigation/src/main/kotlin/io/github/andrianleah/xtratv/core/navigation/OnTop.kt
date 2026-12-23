package io.github.andrianleah.xtratv.core.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder

// A screen that is leaving stays composed, with the focus, while the next one fades in: a second press lands on it. These
// act only for the screen on top, so the press does nothing instead of closing or opening one screen too many.

/** Closes [from]'s screen, unless it is already closing or covered. */
fun NavController.leave(from: NavBackStackEntry) {
    if (currentBackStackEntry == from) popBackStack()
}

/** Opens [route] from [from]'s screen, unless that is already closing or covered. */
fun NavController.open(from: NavBackStackEntry, route: Route, options: NavOptionsBuilder.() -> Unit = {}) {
    if (currentBackStackEntry == from) navigate(route, options)
}
