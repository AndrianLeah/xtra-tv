package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PillButtonTest {
    @get:Rule val compose = createComposeRule()

    /** Mockup component "Button", Size=Regular (76 px) and Size=Compact (48 px, for the live bar's Back to live). */
    @Test
    fun theTwoSizesMatchTheMockup() {
        compose.setContent {
            XtraTvTheme {
                androidx.compose.foundation.layout.Column {
                    PillButton("Try again", {}, Modifier.testTag("regular"))
                    PillButton("Back to live", {}, Modifier.testTag("compact"), size = PillButtonSize.Compact)
                }
            }
        }
        compose.onNodeWithTag("regular").assertHeightIsEqualTo(76.px)
        compose.onNodeWithTag("compact").assertHeightIsEqualTo(48.px)
    }
}
