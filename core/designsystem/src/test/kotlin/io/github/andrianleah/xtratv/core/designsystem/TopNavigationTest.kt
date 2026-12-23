package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.navigation.TopNav
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.TopNavPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Mockup "Following — the person's picture in the top bar": the person watching, after the items, opens "Who's watching?". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TopNavigationTest {
    @get:Rule val compose = createComposeRule()
    private val items = listOf(
        TopNavItem(FollowingRoute, R.string.designsystem_live, R.drawable.ic_following, 0),
        TopNavItem(SettingsRoute, R.string.designsystem_cancel, R.drawable.ic_settings, 1),
    )

    @Test
    fun thePersonsPictureComesLastAndOpensWhoIsWatching() {
        var opened = 0
        compose.setContent { XtraTvTheme { TopNavigation(items, FollowingRoute, {}, person = TopNavPerson("Andrian", null, 0), onPerson = { opened++ }) } }

        val last = compose.onNodeWithContentDescription("Cancel").getUnclippedBoundsInRoot()
        val person = compose.onNodeWithTag("top-person").getUnclippedBoundsInRoot()
        assertTrue("$person after $last", person.left >= last.right)

        compose.onNodeWithTag("top-person").performClick()
        assertEquals(1, opened)
    }

    /** A screen reader is told which screen's item is selected, and hears the focused item's name once. */
    @Test
    fun theScreensItemIsSelectedAndItsNameIsReadOnce() {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { TopNavigation(items, SettingsRoute, {}) }
        }
        val own = compose.onNodeWithContentDescription("Cancel")
        own.assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        compose.onNodeWithContentDescription("LIVE").assertIsNotSelected()
        own.requestFocus()
        compose.waitForIdle()
        compose.onNodeWithText("Cancel", useUnmergedTree = true).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun withoutAPersonNothingIsAdded() {
        compose.setContent { XtraTvTheme { TopNavigation(items, FollowingRoute, {}) } }
        compose.onNodeWithTag("top-person").assertDoesNotExist()
    }

    /** Each person has the colour of their place among the TV's people, as on "Who's watching?": never the app's violet, and it wraps at five. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun eachPersonKeepsTheirColour() {
        var place by mutableIntStateOf(0)
        compose.setContent { XtraTvTheme { TopNavigation(items, FollowingRoute, {}, person = TopNavPerson("Andrian", null, place)) } }
        fun circle(): Color {
            val picture = compose.onNodeWithTag("top-person").captureToImage().toPixelMap()
            // Inside the 44 px circle, left of the initial: the person's padding is 12 px, the circle's centre 34.
            return picture[12 + 6, picture.height / 2]
        }
        fun near(expected: Color, actual: Color) = listOf(expected.red - actual.red, expected.green - actual.green, expected.blue - actual.blue).all { kotlin.math.abs(it) < 0.01f }
        val people = XtraTheme.colors.people
        for (index in 0..4) {
            place = index
            compose.waitForIdle()
            assertTrue("person $index is ${circle()}, not ${people[index]}", near(people[index], circle()))
            assertTrue("person $index is not the app's violet", !near(XtraTheme.palette.primaryKey, circle()))
        }
        for ((index, same) in mapOf(5 to 0, 7 to 2, 9 to 4)) {
            place = index
            compose.waitForIdle()
            assertTrue("place $index wraps to $same: ${circle()}", near(people[same], circle()))
        }
    }

    /** Before the shell has items (sign-in, a screen shown alone), the bar draws nothing, not even the person. */
    @Test
    fun barDrawsNothingWithoutItems() {
        compose.setContent {
            CompositionLocalProvider(LocalTopNav provides TopNav(emptyList(), person = TopNavPerson("Andrian", null, 0)) {}) {
                XtraTvTheme { Box(Modifier.testTag("bar")) { TopNavigationBar(FollowingRoute) } }
            }
        }
        compose.onNodeWithTag("top-person").assertDoesNotExist()
        compose.onNodeWithTag("bar").assertWidthIsEqualTo(0.dp).assertHeightIsEqualTo(0.dp)
    }

    /**
     * The shell's items with the screen's route selected and the person after them, drawn as the screens drew the pill;
     * each goes where the shell says.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun barShowsTheItemsWithTheRouteSelected() {
        val went = mutableListOf<Any>()
        var opened = 0
        val person = TopNavPerson("Andrian", null, 0)
        compose.setContent {
            CompositionLocalProvider(LocalTopNav provides TopNav(items, person, onPerson = { opened++ }) { went += it }) {
                XtraTvTheme {
                    Column {
                        Box(Modifier.testTag("bar")) { TopNavigationBar(SettingsRoute) }
                        Box(Modifier.testTag("settings")) { TopNavigation(items, SettingsRoute, {}, person = person) }
                        Box(Modifier.testTag("following")) { TopNavigation(items, FollowingRoute, {}, person = person) }
                    }
                }
            }
        }
        fun pixels(tag: String): IntArray = compose.onNodeWithTag(tag).captureToImage().toPixelMap().buffer
        // Drawn at another height, a pixel's channel may round a step or two apart.
        fun alike(a: IntArray, b: IntArray) = a.size == b.size && a.indices.all { i ->
            listOf(0, 8, 16, 24).all { shift -> kotlin.math.abs((a[i] shr shift and 0xff) - (b[i] shr shift and 0xff)) <= 2 }
        }
        assertTrue("the bar draws the pill with Settings selected", alike(pixels("settings"), pixels("bar")))
        assertFalse("which item is selected shows", alike(pixels("following"), pixels("bar")))

        compose.onNode(hasContentDescription("Cancel") and hasAnyAncestor(hasTestTag("bar"))).performClick()
        assertEquals(listOf<Any>(SettingsRoute), went)
        compose.onNode(hasTestTag("top-person") and hasAnyAncestor(hasTestTag("bar"))).performClick()
        assertEquals(1, opened)
    }
}
