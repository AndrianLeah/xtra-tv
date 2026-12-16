package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

/**
 * Mockup component "Button", Size: Regular in dialogs and panels and in a group; Compact where a row has less room (the
 * live bar); Large for a page's main action. The heights are the three `xtra.size.control` tokens.
 */
enum class PillButtonSize(internal val height: Dp, internal val padding: Dp) {
    Compact(height = XtraTheme.size.controlCompact, padding = XtraTheme.space.buttonCompact),
    Regular(height = XtraTheme.size.controlRegular, padding = XtraTheme.space.buttonRegular),
    Large(height = XtraTheme.size.controlLarge, padding = XtraTheme.space.buttonLarge),
}

/** What a button sits on at rest: `secondary-container`, and `inverse-surface` (the light pill) when it has focus. */
@Composable
internal fun pillContainer(focused: Boolean): Color =
    if (focused) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.secondaryContainer

/** The label and icon on it: `on-secondary-container` at rest, `inverse-on-surface` on the light pill. */
@Composable
internal fun pillContent(focused: Boolean): Color =
    if (focused) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSecondaryContainer

/** The app's only button (mockup "New code", "Try again"): a pill, light when it has focus, tonal otherwise. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    size: PillButtonSize = PillButtonSize.Regular,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val content = pillContent(focused)
    Row(
        modifier
            .height(size.height)
            .background(pillContainer(focused), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = size.padding),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(XtraTheme.size.iconMedium))
        Text(text, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}
