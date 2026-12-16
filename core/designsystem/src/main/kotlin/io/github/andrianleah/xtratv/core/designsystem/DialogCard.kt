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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.testTag

/**
 * The one dialog: over the scrim, a card 880 wide with radius 48 and padding 56, a [title] in `display-small`, the [body]
 * and the [actions] (a row of buttons; none, no row and no gap for it). Every dialog is this card; [modifier] is for the scrim (a key handler, say). The
 * focus stays in the card: the D-pad cannot leave it for the screen behind. An [icon] (a drawable) sits above the title in a
 * 136 Cookie shape (`size.shape/dialog`, the icon 60).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DialogCard(title: String, modifier: Modifier = Modifier, icon: Int? = null, body: @Composable () -> Unit, actions: (@Composable RowScope.() -> Unit)? = null) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim), contentAlignment = Alignment.Center) {
        Column(
            Modifier.testTag("dialog-card").width(XtraTheme.size.dialogWidth)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.extraLargeIncreased)
                .padding(XtraTheme.space.dialog)
                .focusProperties { onExit = { cancelFocusChange() } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(XtraTheme.space.dialogGap),
        ) {
            if (icon != null) {
                Box(
                    Modifier.testTag("dialog-icon").size(XtraTheme.size.shapeDialog).clip(MaterialShapes.Cookie12Sided.toShape()).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(XtraTheme.size.iconDialog)) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) {
                Text(title, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                body()
            }
            if (actions != null) Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel), content = actions)
        }
    }
}
