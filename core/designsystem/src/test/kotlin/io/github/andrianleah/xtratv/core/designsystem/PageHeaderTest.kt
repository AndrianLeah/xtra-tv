package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The header of a channel's and a category's page, in the title's place: the picture, the lines, then the buttons. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PageHeaderTest {
    @get:Rule val compose = createComposeRule()

    /** The header as the pages draw it, a picture taller than the title's area, on the page every screen shares. */
    private fun show() {
        compose.setContent {
            XtraTvTheme {
                ScreenScaffold(
                    title = {
                        Box(Modifier.testTag("header")) {
                            PageHeader(
                                picture = { Box(it.size(XtraTheme.size.pictureXLarge).testTag("picture")) },
                                lines = {
                                    Text("Luna", Modifier.testTag("name"))
                                    Text("1.2K followers", Modifier.testTag("followers"))
                                },
                                actions = { Box(Modifier.size(200.px, 80.px).testTag("follow")) },
                            )
                        }
                    },
                    navigation = {},
                ) { Box(Modifier.fillMaxSize().testTag("content")) }
            }
        }
        compose.waitForIdle()
    }

    /** From the title's top to content-top: the tabs start under it. */
    @Test
    fun isAsHighAsTheTitleArea() {
        show()
        val space = XtraTheme.space
        val header = compose.onNodeWithTag("header").getBoundsInRoot()
        assertEquals(space.contentTop - space.titleTop, header.bottom - header.top)
        assertEquals(space.titleTop, header.top)
        assertEquals(compose.onNodeWithTag("content").getBoundsInRoot().top, header.bottom)
    }

    /**
     * Taller than the row, the picture rises above it, its bottom on content-top; the lines and the buttons follow `row-x`
     * apart, the lines `group` apart, the buttons a page margin from the right.
     */
    @Test
    fun pictureBottomMeetsTheRowBottom() {
        show()
        val space = XtraTheme.space
        val header = compose.onNodeWithTag("header").getBoundsInRoot()
        val picture = compose.onNodeWithTag("picture").getUnclippedBoundsInRoot()
        assertEquals(header.bottom, picture.bottom)
        assertTrue("$picture rises above $header", picture.top < header.top)

        val name = compose.onNodeWithTag("name").getBoundsInRoot()
        assertEquals(picture.right + space.rowX, name.left)
        assertEquals(name.bottom + space.group, compose.onNodeWithTag("followers").getBoundsInRoot().top)
        assertEquals(compose.onNodeWithTag("content").getBoundsInRoot().right - space.page, compose.onNodeWithTag("follow").getBoundsInRoot().right)
    }
}
