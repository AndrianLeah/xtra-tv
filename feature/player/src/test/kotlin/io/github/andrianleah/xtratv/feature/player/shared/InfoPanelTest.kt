package io.github.andrianleah.xtratv.feature.player.shared

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDateTime
import java.time.ZoneId
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class InfoPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun channelButtonOpensTheChannelPage() {
        var opened: String? = null
        val info = LiveStream("1", "luna", "Luna", null, "title", "Chess", 10, null, null)
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { InfoPanel(info, onChannel = { opened = it }, modifier = Modifier) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Channel").assertIsFocused().performClick()
        assertEquals("luna", opened)
    }

    /** The start is written as the TV's clock is set, and one viewer is one. */
    @Test
    @Config(qualifiers = "en-rUS-w960dp-h540dp-xhdpi")
    fun theStartFollowsTheTvsClockAndOneViewerIsOne() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "12")
        val started = LocalDateTime.of(2026, 12, 15, 21, 5).atZone(ZoneId.systemDefault()).toInstant()
        val info = LiveStream("1", "luna", "Luna", null, "title", "Chess", 1, started.toString(), null)
        compose.setContent { XtraTvTheme { InfoPanel(info, onChannel = {}, modifier = Modifier) } }
        compose.onNodeWithText("9:05", substring = true).assertTextContains("PM", substring = true)
        compose.onNodeWithText("1 viewer").assertExists()
    }

    /** A past broadcast's Info panel is the same panel: the same gaps. */
    @Test
    fun theOnDemandPanelHasTheSameGaps() {
        compose.setContent { XtraTvTheme { OnDemandInfoPanel("Cozy farm", "Chess", "luna", {}, Modifier) } }
        compose.waitForIdle()
        val header = compose.onNodeWithText("Info").getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("Cozy farm").getUnclippedBoundsInRoot()
        val meta = compose.onNodeWithText("Chess").getUnclippedBoundsInRoot()
        val channel = compose.onNodeWithText("Channel").getUnclippedBoundsInRoot()
        assertEquals(8.px.value, (title.top - header.bottom).value, 0.6f)
        assertEquals(12.px.value, (meta.top - title.bottom).value, 0.6f)
        assertEquals(8.px.value, (channel.top - meta.bottom).value, 0.6f)
    }

    /**
     * Pair 33: the first line sits 8 under the panel's title (the file draws 7), the meta lines 12 under each other's
     * line (44 apart), and the Channel button 8 after the last line (the file draws 14 from the line's box).
     */
    @Test
    fun theLinesStandWhereTheFileDrawsThem() {
        val info = LiveStream("1", "luna", "Luna", null, "Cozy farm", "Chess", 4_200, "2026-12-15T10:00:00Z", null)
        compose.setContent { XtraTvTheme { InfoPanel(info, onChannel = {}, modifier = Modifier) } }
        compose.waitForIdle()
        val header = compose.onNodeWithText("Info").getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("Cozy farm").getUnclippedBoundsInRoot()
        val category = compose.onNodeWithText("Chess").getUnclippedBoundsInRoot()
        val viewers = compose.onNodeWithText("viewers", substring = true).getUnclippedBoundsInRoot()
        val live = compose.onNodeWithText("Live for", substring = true).getUnclippedBoundsInRoot()
        val channel = compose.onNodeWithText("Channel").getUnclippedBoundsInRoot()
        assertEquals("title to first line", 8.px.value, (title.top - header.bottom).value, 0.6f)
        assertEquals("first line to category", 12.px.value, (category.top - title.bottom).value, 0.6f)
        assertEquals("category to viewers", 12.px.value, (viewers.top - category.bottom).value, 0.6f)
        assertEquals("viewers to uptime", 12.px.value, (live.top - viewers.bottom).value, 0.6f)
        assertEquals("last line to the button", 8.px.value, (channel.top - live.bottom).value, 0.6f)
    }
}
