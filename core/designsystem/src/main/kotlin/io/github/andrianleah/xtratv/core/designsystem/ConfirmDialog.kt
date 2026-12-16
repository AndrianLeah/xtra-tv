package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource

/**
 * Mockup "Settings — Account, sign-out confirmation": over a dark scrim, a question ([title]), what it means
 * ([message]), Cancel (focused first, so OK by mistake changes nothing) and the [action]. Back cancels. The focus stays
 * in it: the D-pad cannot leave it for the screen behind the scrim.
 */
@Composable
fun ConfirmDialog(title: String, message: String, action: String, onConfirm: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val cancel = remember { FocusRequester() }
    DialogCard(
        title,
        modifier.onPreviewKeyEvent {
            if (it.key == Key.Back || it.key == Key.Escape) {
                if (it.type == KeyEventType.KeyUp) onCancel()
                true
            } else {
                false
            }
        },
        body = { Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer) },
        actions = {
            PillButton(stringResource(R.string.designsystem_cancel), onCancel, Modifier.focusRequester(cancel))
            PillButton(action, onConfirm)
        },
    )
    LaunchedEffect(Unit) { runCatching { cancel.requestFocus() } }
}
