package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The page every screen shares: a title at the page margin, the navigation at the top end, the content under both. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ScreenScaffoldTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun titleAndNavigationSitOnTheTokens() {
        compose.setContent {
            XtraTvTheme {
                ScreenScaffold(
                    title = { Box(Modifier.size(400.px, 76.px).testTag("title")) },
                    navigation = { Box(Modifier.size(500.px, 84.px).testTag("navigation")) },
                ) { Box(Modifier.fillMaxSize().testTag("content")) }
            }
        }
        val space = XtraTheme.space
        val title = compose.onNodeWithTag("title").getBoundsInRoot()
        assertEquals("title x", space.page, title.left)
        assertEquals("title y", space.titleTop, title.top)
        assertEquals("title x in px", 116.px, title.left)
        assertEquals("title y in px", 84.px, title.top)

        val navigation = compose.onNodeWithTag("navigation").getBoundsInRoot()
        val root = compose.onNodeWithTag("content").getBoundsInRoot().right
        assertEquals("navigation y", space.navTop, navigation.top)
        assertEquals("navigation end", root - space.navEnd, navigation.right)
        assertEquals("navigation y in px", 92.px, navigation.top)
        assertEquals("navigation end in px", 1920.px - 116.px, navigation.right)

        val content = compose.onNodeWithTag("content").getBoundsInRoot()
        assertEquals("content y", space.contentTop, content.top)
        assertEquals("content y in px", 240.px, content.top)
    }
}
