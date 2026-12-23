package io.github.andrianleah.xtratv.feature.player.shared

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SeekBarTest {
    @get:Rule val compose = createComposeRule()

    /** Each press moves the target 10 s; the video seeks once, to the target, when the key is let go. */
    @Test
    fun pressesMoveTheTargetAndReleaseSeeks() {
        val seeks = mutableListOf<Long>()
        var shown: Long? = -1
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            val focus = remember { FocusRequester() }
            var target by remember { mutableStateOf<Long?>(null) }
            // As the screen does: once a seek is asked, the known position is the target.
            var position by remember { mutableLongStateOf(60_000L) }
            shown = target
            XtraTvTheme {
                SeekBar(
                    positionMs = position, durationMs = 600_000, target = target, width = 565.dp,
                    onTarget = { target = it }, onSeek = { seeks += it; position = it }, onPlayPause = {},
                    modifier = Modifier.focusRequester(focus),
                )
            }
            SideEffect { focus.requestFocus() }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("seek-bar").performKeyInput { pressKey(Key.DirectionRight); pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        assertEquals(listOf(70_000L, 80_000L), seeks)

        compose.onNodeWithTag("seek-bar").performKeyInput { pressKey(Key.DirectionLeft) }
        compose.waitForIdle()
        assertEquals(70_000L, seeks.last())
        assertNull(shown)
    }

    /** A Right whose letting go never came: the next other key seeks to the target and ends the seek, so nothing stays stuck on it. */
    @Test
    fun anotherKeyEndsASeekWhoseKeyWasNeverLetGo() {
        val seeks = mutableListOf<Long>()
        var shown: Long? = -1
        bar(seeks) { shown = it }

        compose.onNodeWithTag("seek-bar").performKeyInput { keyDown(Key.DirectionRight) }
        compose.waitForIdle()
        assertEquals(70_000L, shown)
        assertEquals(emptyList<Long>(), seeks)

        compose.onNodeWithTag("seek-bar").performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        assertEquals(listOf(70_000L), seeks)
        assertNull(shown)
    }

    /** The bar goes away in the middle of a seek (the video ended, say): its target goes with it, and nothing seeks. */
    @Test
    fun aBarThatGoesInTheMiddleOfASeekLeavesNoTarget() {
        val seeks = mutableListOf<Long>()
        var shown: Long? = -1
        var visible by mutableStateOf(true)
        bar(seeks, { visible }) { shown = it }

        compose.onNodeWithTag("seek-bar").performKeyInput { keyDown(Key.DirectionRight) }
        compose.waitForIdle()
        assertEquals(70_000L, shown)

        compose.runOnIdle { visible = false }
        compose.waitForIdle()
        assertNull(shown)
        assertEquals(emptyList<Long>(), seeks)
    }

    /** A focused bar at 1:00 of 10:00, its target kept outside it as the screens do and reported through [shown]. */
    private fun bar(seeks: MutableList<Long>, visible: () -> Boolean = { true }, shown: (Long?) -> Unit) {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            val focus = remember { FocusRequester() }
            var target by remember { mutableStateOf<Long?>(null) }
            shown(target)
            XtraTvTheme {
                if (visible()) {
                    SeekBar(
                        positionMs = 60_000, durationMs = 600_000, target = target, width = 565.dp,
                        onTarget = { target = it }, onSeek = { seeks += it }, onPlayPause = {},
                        modifier = Modifier.focusRequester(focus),
                    )
                    SideEffect { focus.requestFocus() }
                }
            }
        }
        compose.waitForIdle()
    }
}
