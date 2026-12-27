package io.github.andrianleah.xtratv.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.designsystem.Opening
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.navigation.AppStartScope
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.TopNav
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.TopNavPerson
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.settings.WithLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

fun topNavigation(entries: Set<FeatureEntry>): List<TopNavItem> = entries.mapNotNull { it.topNavItem }.sortedBy { it.order }

/** Nobody on the TV: Sign in. Otherwise "Who's watching?", whose start rule may go straight in (Plan 8). */
fun startRoute(people: List<Person>): Route = if (people.isEmpty()) SignInRoute() else WhoRoute(auto = true)

/**
 * The app: one `NavHost` built from every registered feature. [initialRoute] opens on top of the start route.
 * [person] is who is watching, for the top bar, and [people] everyone on the TV: the person's place in that list is their colour; each [startAgain] (back after half an hour away) runs the start rule
 * again with nothing left behind. The screens are in [language], "Who's watching?" in [deviceLanguage]: it is for everyone.
 * All of it wears [XtraTvTheme]. Over all of it, at first, the [Opening] Android already shows while the app starts; [onOpened]: it is leaving, so the
 * window behind the screens can be black again. [onPage]: a screen is about to show, by its [kind].
 */
@Composable
fun Shell(
    entries: Set<FeatureEntry>,
    start: Route,
    initialRoute: Route? = null,
    person: StateFlow<Person?> = MutableStateFlow(null),
    people: StateFlow<List<Person>> = MutableStateFlow(emptyList()),
    startAgain: Flow<Unit> = emptyFlow(),
    language: StateFlow<Locale> = MutableStateFlow(Locale.getDefault()),
    deviceLanguage: StateFlow<Locale> = language,
    onOpened: () -> Unit = {},
    onPage: (String) -> Unit = {},
) {
    val navController = rememberNavController()
    // Here rather than in an effect, which comes after the first screen: it is known before the screen is made.
    val _ = remember(navController) {
        NavController.OnDestinationChangedListener { _, destination, _ -> destination.kind?.let(onPage) }.also(navController::addOnDestinationChangedListener)
    }
    val items = remember(entries) { topNavigation(entries) }
    val watching by person.collectAsStateWithLifecycle()
    val everyone by people.collectAsStateWithLifecycle()
    val topNav = remember(items, watching, everyone) {
        TopNav(
            items,
            person = watching?.let { who -> TopNavPerson(who.displayName ?: who.login.orEmpty(), who.pictureUrl, everyone.indexOfFirst { it.id == who.id }.coerceAtLeast(0)) },
            onPerson = { navController.navigate(WhoRoute()) { launchSingleTop = true } },
        ) { route ->
            navController.navigate(route) {
                // Following is at the bottom once someone is watching (the start screens leave nothing behind).
                popUpTo(FollowingRoute) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val shown by navController.currentBackStackEntryAsState()
    val chosen by language.collectAsStateWithLifecycle()
    val device by deviceLanguage.collectAsStateWithLifecycle()
    var opened by remember { mutableStateOf(false) }
    val openingGone = remember { MutableStateFlow(false) }
    XtraTvTheme {
        Box {
            WithLanguage(if (shown?.destination?.hasRoute<WhoRoute>() == true) device else chosen) {
                CompositionLocalProvider(LocalTopNav provides topNav) {
                    NavHost(navController = navController, startDestination = start) {
                        entries.forEach { entry -> with(entry) { register(navController) } }
                    }
                }
            }
            Opening(leaving = opened, onGone = { openingGone.value = true })
        }
    }
    // The app's first frame has no screen, and the start rule may go straight through "Who's watching?": the opening
    // leaves once a screen has stayed for a few frames.
    LaunchedEffect(shown?.id) {
        if (shown == null || opened) return@LaunchedEffect
        repeat(SETTLED_FRAMES) { withFrameNanos { } }
        opened = true
        onOpened()
    }
    val startScope = remember(navController, items) {
        object : AppStartScope {
            override suspend fun offer(route: Route, wanted: () -> Boolean) {
                openingGone.first { it }
                navController.currentBackStackEntryFlow.first { isTopLevel(it.destination, items) }
                if (wanted()) navController.navigate(route) { launchSingleTop = true }
            }
        }
    }
    // The initial route first (once someone is watching), so an offer made at start sees where the user really is.
    LaunchedEffect(Unit) {
        if (initialRoute != null) {
            navController.currentBackStackEntryFlow.first { isTopLevel(it.destination, items) }
            navController.navigate(initialRoute)
        }
        entries.forEach { entry -> launch { with(entry) { startScope.onAppStart() } } }
    }
    LaunchedEffect(startAgain) {
        startAgain.collect { navController.startOver(WhoRoute(auto = true), topNav.routes) }
    }
}

private const val SETTLED_FRAMES = 4

/** "Player" for a [PlayerRoute][io.github.andrianleah.xtratv.core.navigation.PlayerRoute]: which kind of screen, without whose channel or what was searched for. */
val NavDestination.kind: String? get() = route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')?.removeSuffix("Route")

/** A screen of the top navigation: where an offer may show (never "Who's watching?" or Sign in). */
fun isTopLevel(destination: NavDestination, items: List<TopNavItem>): Boolean = items.any { destination.hasRoute(it.route::class) }
