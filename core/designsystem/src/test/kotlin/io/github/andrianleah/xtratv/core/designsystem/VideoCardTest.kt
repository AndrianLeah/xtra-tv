package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.Video
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class VideoCardTest {
    @get:Rule val compose = createComposeRule()

    /** One height, the token's and the design file's: 398 × 302 px. */
    @Test
    fun theCardIs398By302() {
        compose.setContent {
            XtraTvTheme { VideoCard("A title", "3 days ago", null, "1:02:03", "3 days ago", 0.4f, null, {}, Modifier.testTag("card")) }
        }
        compose.onNodeWithTag("card").assertWidthIsEqualTo(398.px).assertHeightIsEqualTo(302.px)
    }

    private val now = Instant.parse("2026-12-18T08:00:00Z")

    @Test
    fun videoOverloadShowsDurationAndAge() {
        val video = Video("1", "A title", 3723, "2026-12-17T08:00:00Z", 10, null, "luna", "Luna")
        compose.setContent { XtraTvTheme { VideoCard(video, "Luna", now, {}) } }
        compose.onNodeWithText("1:02:03").assertIsDisplayed()
        compose.onNodeWithText("1 day ago").assertIsDisplayed()
    }

    @Test
    fun clipOverloadUsesItsThumbnailAndDuration() {
        val clip = Clip("slug", "A clip", 45, 10, "Rick", null, "2026-12-17T08:00:00Z", "luna", "Luna")
        compose.setContent { XtraTvTheme { VideoCard(clip, "Luna", now, {}) } }
        compose.onNodeWithText("0:45").assertIsDisplayed()
        compose.onNodeWithText("A clip").assertIsDisplayed()
    }

    @Test
    fun clipOverloadWithoutNowShowsNoAge() {
        val clip = Clip("slug", "A clip", 45, 10, "Rick", null, "2026-12-17T08:00:00Z", "luna", "Luna")
        compose.setContent { XtraTvTheme { VideoCard(clip, "Luna", null, {}) } }
        compose.onNodeWithText("1 day ago").assertDoesNotExist()
    }
}
