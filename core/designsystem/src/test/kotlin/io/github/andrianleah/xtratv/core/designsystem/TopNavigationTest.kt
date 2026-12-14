package io.github.andrianleah.xtratv.core.designsystem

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
        compose.setContent { XtraTvTheme { TopNavigation(items, FollowingRoute, {}, person = TopNavPerson("Andrian", null), onPerson = { opened++ }) } }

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
}
