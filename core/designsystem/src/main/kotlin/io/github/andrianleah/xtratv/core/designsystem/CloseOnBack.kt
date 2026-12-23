package io.github.andrianleah.xtratv.core.designsystem

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Back closes the panel or the dialog that wears it, instead of the screen under it: as a key (with Escape) up to Android
 * 15, from the system since 16, which sends apps no Back key.
 */
@Composable
internal fun Modifier.closeOnBack(onClose: () -> Unit): Modifier {
    BackHandler(onBack = onClose)
    return onPreviewKeyEvent {
        if (it.key == Key.Back || it.key == Key.Escape) {
            if (it.type == KeyEventType.KeyUp) onClose()
            true
        } else {
            false
        }
    }
}
