package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.TopNavPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
}
