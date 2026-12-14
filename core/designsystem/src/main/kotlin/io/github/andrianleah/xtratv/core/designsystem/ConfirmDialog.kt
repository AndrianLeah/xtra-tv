package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.res.stringResource

/**
 * Mockup "Settings — Account, sign-out confirmation": over a dark scrim, a question ([title]), what it means
 * ([message]), Cancel (focused first, so OK by mistake changes nothing) and the [action]. Back cancels. The focus stays
 * in it: the D-pad cannot leave it for the screen behind the scrim.
 */
@Composable
fun ConfirmDialog(title: String, message: String, action: String, onConfirm: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val cancel = remember { FocusRequester() }
    Box(
        modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)).onPreviewKeyEvent {
            if (it.key == Key.Back || it.key == Key.Escape) {
                if (it.type == KeyEventType.KeyUp) onCancel()
                true
            } else {
                false
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(880.px).background(XtraColors.Toolbar, RoundedCornerShape(48.px)).padding(56.px)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(28.px),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.px)) {
                Text(title, style = XtraType.display(52), color = XtraColors.Text)
                Text(message, style = XtraType.body(26), color = XtraColors.ChipText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.px)) {
                PillButton(stringResource(R.string.designsystem_cancel), onCancel, Modifier.focusRequester(cancel), unfocusedColor = XtraColors.ButtonOnSurface)
                PillButton(action, onConfirm, unfocusedColor = XtraColors.ButtonOnSurface)
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { cancel.requestFocus() } }
}
