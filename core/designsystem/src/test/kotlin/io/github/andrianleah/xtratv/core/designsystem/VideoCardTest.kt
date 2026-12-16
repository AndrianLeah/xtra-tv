package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
}
