package io.github.andrianleah.xtratv.feature.following

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

/**
 * Key input from the first frame, as on a TV remote. Tests otherwise start in touch mode, where cards cannot take
 * focus, so focus a screen requests when it appears would fail only in the test.
 */
@Composable
internal fun TvMode(content: @Composable () -> Unit) {
    val inputMode = LocalInputModeManager.current
    SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
    content()
}
