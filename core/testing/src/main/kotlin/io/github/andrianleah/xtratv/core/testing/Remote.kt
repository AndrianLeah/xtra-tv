package io.github.andrianleah.xtratv.core.testing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey

/**
 * Key input from the first frame, as on a TV remote; the first line of a test's content. Tests otherwise start in touch
 * mode, where cards cannot take focus, so focus a screen requests when it appears would fail only in the test.
 */
@Composable
fun KeyInput() {
    val inputMode = LocalInputModeManager.current
    SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
}

/** [content] with [KeyInput]. */
@Composable
fun TvMode(content: @Composable () -> Unit) {
    KeyInput()
    content()
}

/** Presses [key] on the remote [times] times. */
fun ComposeContentTestRule.press(key: Key, times: Int = 1) {
    waitForIdle()
    repeat(times) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }
}
