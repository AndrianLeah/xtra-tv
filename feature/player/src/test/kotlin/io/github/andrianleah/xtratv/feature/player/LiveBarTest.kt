package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.feature.player.shared.PlaybackTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class LiveBarTest {
    @get:Rule val compose = createComposeRule()

    private val rewinds = mutableListOf<Long>()
    private val seeks = mutableListOf<Long>()
    private var backToLive = 0

    @Composable
    private fun Bar(position: LivePosition, canRewind: Boolean = true, behindMs: Long = 0, positionMs: Long = 0, durationMs: Long = 0) {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        LiveBar(
            position = position, playback = PlaybackTime(positionMs, durationMs, behindMs), uptimeMs = 11_560_000,
            canRewind = canRewind, onRewind = { rewinds += it }, onSeek = { seeks += it }, onBackToLive = { backToLive++ },
            barFocus = remember { FocusRequester() }, modifier = Modifier.width(1328.px),
        )
    }

    @Test
    fun behindLabelFormats() {
        assertEquals("−0:18", behindLabel(18_000))
        assertEquals("−1:05:30", behindLabel(3_930_000))
        assertEquals("−0:00", behindLabel(-5))
    }

    @Test
    fun liveShowsTheLiveMark() {
        compose.setContent { XtraTvTheme { Bar(LivePosition.Live) } }
        compose.onNodeWithText("LIVE").assertExists()
        compose.onNodeWithText("3:12:40").assertExists()
        compose.onNodeWithText("Back to live").assertDoesNotExist()
    }

    @Test
    fun leftOnTheLiveBarRewinds() {
        compose.setContent { XtraTvTheme { Bar(LivePosition.Live) } }
        compose.onNodeWithTag("seek-bar").requestFocus()
        compose.onNodeWithTag("seek-bar").performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(listOf(10_000L), rewinds)
    }

    @Test
    fun withoutARecordingTheLiveBarDoesNotRewind() {
        compose.setContent { XtraTvTheme { Bar(LivePosition.Live, canRewind = false) } }
        compose.onNodeWithTag("seek-bar").requestFocus()
        compose.onNodeWithTag("seek-bar").assertIsNotFocused()
        assertEquals(emptyList<Long>(), rewinds)
    }

    @Test
    fun behindShowsHowFarAndBackToLive() {
        compose.setContent {
            XtraTvTheme { Bar(LivePosition.Behind(BehindReason.AdBreak), behindMs = 18_000, positionMs = 11_542_000, durationMs = 11_560_000) }
        }
        compose.onNodeWithText("−0:18").assertExists()
        compose.onNodeWithText("LIVE").assertDoesNotExist()
        compose.onNodeWithText("Back to live").requestFocus()
        compose.onNodeWithText("Back to live").assertIsFocused()
        compose.onNodeWithText("Back to live").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(1, backToLive)
    }

    @Test
    fun behindTheBarSeeksTheRecording() {
        compose.setContent {
            XtraTvTheme { Bar(LivePosition.Behind(BehindReason.Rewind), behindMs = 600_000, positionMs = 10_960_000, durationMs = 11_560_000) }
        }
        compose.onNodeWithTag("seek-bar").requestFocus()
        compose.onNodeWithTag("seek-bar").performKeyInput { pressKey(Key.DirectionLeft) }
        assertEquals(listOf(10_950_000L), seeks)
    }

    /** Right seeks forward; at the recording's end there is nothing left to seek, and Right reaches Back to live. */
    @Test
    fun rightAtTheEndReachesBackToLive() {
        compose.setContent {
            XtraTvTheme { Bar(LivePosition.Behind(BehindReason.AdBreak), behindMs = 18_000, positionMs = 11_560_000, durationMs = 11_560_000) }
        }
        compose.onNodeWithTag("seek-bar").requestFocus()
        compose.onNodeWithTag("seek-bar").performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNodeWithText("Back to live").assertIsFocused()
    }

    @Test
    fun theChipSaysAdBreakSkipped() {
        compose.setContent { XtraTvTheme { AdBreakChip(18, Modifier) } }
        compose.onNodeWithText("Ad break skipped · 18 s behind").assertExists()
    }

    @Test
    fun noChipWithoutSeconds() {
        compose.setContent { XtraTvTheme { AdBreakChip(null, Modifier) } }
        compose.onNodeWithText("Ad break skipped", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun italianCopy() {
        compose.setContent {
            XtraTvTheme {
                Column {
                    Bar(LivePosition.Live)
                    Bar(LivePosition.Behind(BehindReason.AdBreak), behindMs = 18_000, positionMs = 1_000, durationMs = 19_000)
                    AdBreakChip(18, Modifier)
                }
            }
        }
        compose.onNodeWithText("IN DIRETTA").assertExists()
        compose.onNodeWithText("Torna in diretta").assertExists()
        compose.onNodeWithText("Pausa pubblicitaria saltata · 18 s indietro").assertExists()
    }

    /** Mockup 2: 20 px between the bar's end and "−0:18"; at 10 the focused thumb touched the label (emulator, 2026-12-14). */
    @Test
    fun behindTheLabelClearsTheThumb() {
        compose.setContent {
            XtraTvTheme { Bar(LivePosition.Behind(BehindReason.AdBreak), behindMs = 18_000, positionMs = 11_542_000, durationMs = 11_560_000) }
        }
        val bar = compose.onNodeWithTag("seek-bar").fetchSemanticsNode().boundsInRoot
        val label = compose.onNodeWithText("\u22120:18").fetchSemanticsNode().boundsInRoot
        val gapDp = with(compose.density) { (label.left - bar.right).toDp() }
        assertEquals(20.px.value, gapDp.value, 0.5f)
    }
}
