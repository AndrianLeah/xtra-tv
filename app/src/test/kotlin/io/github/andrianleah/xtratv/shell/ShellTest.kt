package io.github.andrianleah.xtratv.shell

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.designsystem.TopNavigationBar
import io.github.andrianleah.xtratv.core.navigation.AppStartScope
import io.github.andrianleah.xtratv.core.navigation.BrowseRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.testing.KeyInput
import io.github.andrianleah.xtratv.core.testing.press
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.settings.R as SettingsR

@RunWith(RobolectricTestRunner::class)
class ShellTest {
    @get:Rule val compose = createComposeRule()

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

    /** Plan 8: nobody → Sign in; otherwise "Who's watching?", whose start rule may go straight in. */
    @Test
    fun startRouteFollowsThePeople() {
        assertEquals(SignInRoute(), startRoute(emptyList()))
        assertEquals(WhoRoute(auto = true), startRoute(listOf(Person("a", "1", "a", "A", null))))
    }

    private object Following : FeatureEntry {
        override val topNavItem = TopNavItem(FollowingRoute, label = 1, icon = 0, order = 0)
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<FollowingRoute> {
                val topNav = LocalTopNav.current
                Column {
                    Button(onClick = { topNav.navigate(BrowseRoute) }) { Text("following: to browse") }
                    Button(onClick = { navController.navigate(WhoRoute()) }) { Text("following: who") }
                }
            }
        }
    }

    private object Browse : FeatureEntry {
        override val topNavItem = TopNavItem(BrowseRoute, label = 2, icon = 0, order = 1)
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<BrowseRoute> {
                val topNav = LocalTopNav.current
                var presses by rememberSaveable { mutableIntStateOf(0) }
                Column {
                    Button(onClick = { presses++ }) { Text("browse $presses") }
                    Button(onClick = { topNav.navigate(FollowingRoute) }) { Text("browse: to following") }
                }
            }
        }
    }

    private object Player : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<PlayerRoute> { Text("playing") }
        }
    }

    /** What a crash's report says of where it was: the kind of screen, never whose channel, known before the screen is made. */
    @Test
    fun aScreenIsToldByItsKindAloneBeforeItIsMade() {
        val told = mutableListOf<String>()
        var atFirst = emptyList<String>()
        val first = object : FeatureEntry {
            override val topNavItem = TopNavItem(FollowingRoute, label = 1, icon = 0, order = 0)
            override fun NavGraphBuilder.register(navController: NavController) {
                composable<FollowingRoute> {
                    remember { told.toList().also { atFirst = it } }
                    Button(onClick = { navController.navigate(PlayerRoute("lunaplays", zap = "polarnotes")) }) { Text("play") }
                }
            }
        }
        compose.setContent { Shell(setOf(first, Player), start = FollowingRoute, onPage = { told += it }) }
        compose.onNodeWithText("play").performClick()
        compose.waitForIdle()
        assertEquals(listOf("Following"), atFirst)
        assertEquals(listOf("Following", "Player"), told)
    }

    private object Who : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<WhoRoute> {
                val topLevel = LocalTopNav.current.routes
                Button(onClick = { navController.startOver(FollowingRoute, topLevel) }) { Text("choose") }
            }
        }
    }

    /** Review Focus 5: a tab saved for the previous person (here Browse, pressed once) is not restored for the next. */
    @Test
    fun theStartScreenAfterASwitchHasNothingBehind() {
        compose.setContent {
            // A remote's presses keep the app in keyboard mode, where a button holds the focus.
            KeyInput()
            Shell(setOf(Following, Browse, Who), start = FollowingRoute)
        }
        compose.waitForIdle()
        compose.press(Key.DirectionDown)
        compose.onNodeWithText("following: to browse").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("browse 0").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("browse 1").assertExists()
        // Back on Following, Browse's state is saved for its tab.
        compose.onNodeWithText("browse: to following").performClick()
        compose.onNodeWithText("following: who").performClick()
        compose.onNodeWithText("choose").performClick()

        compose.onNodeWithText("following: to browse").performClick()

        compose.onNodeWithText("browse 0").assertExists()
    }

    /** A text in the language shown, and a way to the other screen. */
    private fun reading(route: Route, name: String, to: Route) = object : FeatureEntry {
        override val topNavItem: TopNavItem? = null
        override fun NavGraphBuilder.register(navController: NavController) {
            val screen: @androidx.compose.runtime.Composable () -> Unit = {
                Button(onClick = { navController.navigate(to) }) { Text("$name ${stringResource(SettingsR.string.settings_off)}") }
            }
            if (route is WhoRoute) composable<WhoRoute> { screen() } else composable<FollowingRoute> { screen() }
        }
    }

    @Test
    fun whoIsInTheDevicesLanguage() {
        compose.setContent {
            Shell(
                setOf(reading(FollowingRoute, "following", WhoRoute()), reading(WhoRoute(), "who", FollowingRoute)), start = FollowingRoute,
                language = MutableStateFlow(Locale.ITALIAN), deviceLanguage = MutableStateFlow(Locale.ENGLISH),
            )
        }
        compose.onNodeWithText("following Spento").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("who Off").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("following Spento").assertExists()
    }

    /** Goes on by itself, as the start does with one person. */
    private object GoesStraightIn : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<WhoRoute> {
                LaunchedEffect(Unit) { navController.startOver(FollowingRoute, listOf(FollowingRoute)) }
            }
        }
    }

    /**
     * The app's first frame has no screen yet, and the start rule may pass through "Who's watching?" (seen on the
     * emulator as half a second of black): the opening covers all of it and leaves once, over the screen that stays.
     */
    @Test
    fun theOpeningStaysUntilTheScreenThatStays() {
        compose.mainClock.autoAdvance = false
        var opened = 0
        compose.setContent { Shell(setOf(Following, Browse, GoesStraightIn), start = WhoRoute(auto = true), onOpened = { opened++ }) }
        compose.onNodeWithTag("opening").assertIsDisplayed()
        assertEquals("not with the first frame", 0, opened)
        var frames = 0
        while (opened == 0 && frames++ < 60) compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("following: who").assertExists()
        compose.onNodeWithTag("opening").assertExists()
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("opening").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("following: who").performClick()
        compose.waitForIdle()
        assertEquals("once", 1, opened)
        compose.onNodeWithTag("opening").assertDoesNotExist()
    }

    /** While the opening leaves, the remote already works on the screen below. */
    @Test
    fun theScreenBelowTheOpeningAlreadyAnswers() {
        compose.mainClock.autoAdvance = false
        compose.setContent { Shell(setOf(Following, Browse, Who), start = FollowingRoute) }
        repeat(8) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag("opening").assertExists()
        compose.onNodeWithText("following: who").performClick()
        repeat(4) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("choose").assertExists()
        compose.onNodeWithTag("opening").assertExists()
    }

    private object OffersBrowse : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) = Unit
        override suspend fun AppStartScope.onAppStart() = offer(BrowseRoute)
    }

    /** An update's notice came over the opening's beams as soon as there was a screen (emulator, 2026-12-15). */
    @Test
    fun anOfferAtTheStartWaitsForTheOpeningToLeave() {
        compose.mainClock.autoAdvance = false
        var opened = 0
        compose.setContent { Shell(setOf(Following, Browse, OffersBrowse), start = FollowingRoute, onOpened = { opened++ }) }
        var frames = 0
        while (opened == 0 && frames++ < 60) compose.mainClock.advanceTimeByFrame()
        repeat(10) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithTag("opening").assertExists()
        compose.onNodeWithText("browse 0").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("opening").assertDoesNotExist()
        compose.onNodeWithText("browse 0").assertExists()
    }

    /** A screen whose own control sits at the left, under the top bar, so the nearest item there is the first, not its own. */
    private class BarScreen(route: Route, private val own: Int, private val below: String) {
        val item = TopNavItem(route, own, DesignR.drawable.ic_settings, if (route == FollowingRoute) 0 else 1)
        val entry = object : FeatureEntry {
            override val topNavItem = item
            override fun NavGraphBuilder.register(navController: NavController) {
                if (route == FollowingRoute) composable<FollowingRoute> { content(route) } else composable<SettingsRoute> { content(route) }
            }
        }

        @Composable
        private fun content(route: Route) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.align(Alignment.TopStart)) { TopNavigationBar(route) }
                val focus = remember { FocusRequester() }
                Button(onClick = {}, modifier = Modifier.align(Alignment.BottomStart).focusRequester(focus)) { Text(below) }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
        }
    }

    /** From Settings, Up goes to Settings in the top bar, not to Following, the nearest item to a control on the left. */
    @Test
    fun upFromSettingsEntersTheTopBarOnSettings() {
        val following = BarScreen(FollowingRoute, DesignR.string.designsystem_live, "following below")
        val settings = BarScreen(SettingsRoute, DesignR.string.designsystem_cancel, "settings below")
        compose.setContent {
            // A remote's presses keep the app in keyboard mode, where a button holds the focus.
            KeyInput()
            Shell(setOf(following.entry, settings.entry), start = SettingsRoute)
        }
        compose.waitForIdle()
        compose.onNodeWithText("settings below").assertIsFocused()

        compose.onRoot().performKeyInput { pressKey(Key.DirectionUp) }

        compose.onNodeWithContentDescription(ApplicationProvider.getApplicationContext<Context>().getString(DesignR.string.designsystem_cancel)).assertIsFocused()
    }

    /** Left to another item, Down into the screen and Up again: the bar is entered on the screen's own item, not the one left. */
    @Test
    fun upAgainAfterVisitingAnotherItemStillEntersOnSettings() {
        val following = BarScreen(FollowingRoute, DesignR.string.designsystem_live, "following below")
        val settings = BarScreen(SettingsRoute, DesignR.string.designsystem_cancel, "settings below")
        compose.setContent {
            KeyInput()
            Shell(setOf(following.entry, settings.entry), start = SettingsRoute)
        }
        compose.waitForIdle()
        val own = ApplicationProvider.getApplicationContext<Context>().getString(DesignR.string.designsystem_cancel)
        val other = ApplicationProvider.getApplicationContext<Context>().getString(DesignR.string.designsystem_live)
        compose.press(Key.DirectionUp)
        compose.onNodeWithContentDescription(own).assertIsFocused()
        compose.press(Key.DirectionLeft)
        compose.onNodeWithContentDescription(other).assertIsFocused()
        compose.press(Key.DirectionDown)
        compose.onNodeWithText("settings below").assertIsFocused()

        compose.press(Key.DirectionUp)

        compose.onNodeWithContentDescription(own).assertIsFocused()
    }
}
