package io.github.andrianleah.xtratv.core.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

/** One item of the top navigation pill. Lower [order] comes first. */
data class TopNavItem(val route: Route, @StringRes val label: Int, @DrawableRes val icon: Int, val order: Int)

/**
 * What a feature module contributes to the shell, through a Hilt `@IntoSet` binding: its destinations, and
 * optionally an item in the top navigation. The shell knows no feature by name.
 */
interface FeatureEntry {
    val topNavItem: TopNavItem? get() = null

    fun NavGraphBuilder.register(navController: NavController)

    /** Runs once when the app starts (the update check); it may [AppStartScope.offer] a screen. Does nothing by default. */
    suspend fun AppStartScope.onAppStart() {}
}

/** What a feature may do when the app starts. */
interface AppStartScope {
    /**
     * Shows [route] once the user is on the start screen or a top navigation screen: never over a stream. Not if it is no
     * longer [wanted] by then.
     */
    suspend fun offer(route: Route, wanted: () -> Boolean = { true })
}

/** The top navigation as the shell built it: screens with a header draw it with the design system's pill. */
data class TopNav(
    val items: List<TopNavItem>,
    /** The person watching (Plan 8), shown after the items; [onPerson] opens "Who's watching?". */
    val person: TopNavPerson? = null,
    val onPerson: () -> Unit = {},
    val navigate: (route: Route) -> Unit,
) {
    /** The screens the top navigation opens: [startOver] forgets what each had saved. */
    val routes: List<Route> get() = items.map { it.route }
}

/**
 * The person watching, as the top bar shows them: their picture, and their name when focused. [colourIndex] is their
 * place in the TV's list of people: the picture takes the colour of that place (`people[colourIndex % 5]`), as on "Who's watching?".
 */
data class TopNavPerson(val name: String, val pictureUrl: String?, val colourIndex: Int)

val LocalTopNav = staticCompositionLocalOf { TopNav(emptyList()) {} }
