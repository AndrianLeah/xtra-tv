package io.github.andrianleah.xtratv.feature.update

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.update.Version
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class UpdateDialogTest {
    @get:Rule val compose = createComposeRule()

    private fun show(ui: UpdateUi) = compose.setContent {
        TvMode {
            XtraTvTheme {
                UpdateDialogContent(ui, newer, Version(0, 3, 2), canOpenSettings = true, onUpdate = {}, onLater = {}, onRetry = {}, onOpenSettings = {})
            }
        }
    }

    /** Mockup "Update available". */
    @Test
    fun offerFocusesUpdate() {
        show(UpdateUi.Offer(newer, Version(0, 3, 2)))
        compose.waitForIdle()
        compose.onNodeWithText("Update available").assertExists()
        compose.onNodeWithText("Xtra TV 0.4.0 · you have 0.3.2").assertExists()
        compose.onNodeWithText("•  7TV zero-width emotes").assertExists()
        compose.onNodeWithText("Update").assertIsFocused()
    }

    /** Mockup "Update — downloading". */
    @Test
    fun downloadingShowsMegabytes() {
        show(UpdateUi.Downloading(9_856_614, 16_357_785))
        compose.onNodeWithText("Downloading · 9.4 of 15.6 MB").assertExists()
    }

    /** Mockup "Update — download failed". */
    @Test
    fun failedFocusesTryAgain() {
        show(UpdateUi.DownloadFailed(9_856_614, 16_357_785))
        compose.waitForIdle()
        compose.onNodeWithText("Couldn’t download the update").assertExists()
        compose.onNodeWithText("Stopped at 9.4 of 15.6 MB. Check the Shield’s network connection.").assertExists()
        compose.onNodeWithText("Try again").assertIsFocused()
    }

    /** Android closes the app when "Install unknown apps" changes (seen on the Shield): the dialog says so up front. */
    @Test
    fun missingPermissionSaysAndroidClosesTheApp() {
        show(UpdateUi.NeedsPermission)
        compose.onNodeWithText("Allow Xtra TV to install updates").assertExists()
        compose.onNodeWithText(
            "On the Shield: Settings → Device Preferences → Security & restrictions → Unknown sources → Xtra TV. " +
                "Android then closes Xtra TV: open it again and choose Update.",
        ).assertExists()
    }
}
