package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.testTag

/**
 * The one dialog: over the scrim, a card 880 wide with radius 48 and padding 56, a [title] in `display-small`, the [body]
 * and the [actions] (a row of buttons). Every dialog is this card; [modifier] is for the scrim (a key handler, say). The
 * focus stays in the card: the D-pad cannot leave it for the screen behind.
 */
@Composable
fun DialogCard(title: String, modifier: Modifier = Modifier, body: @Composable () -> Unit, actions: @Composable RowScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim), contentAlignment = Alignment.Center) {
        Column(
            Modifier.testTag("dialog-card").width(XtraTheme.size.dialogWidth)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.extraLargeIncreased)
                .padding(XtraTheme.space.dialog)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(XtraTheme.space.dialogGap),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) {
                Text(title, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                body()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel), content = actions)
        }
    }
}
