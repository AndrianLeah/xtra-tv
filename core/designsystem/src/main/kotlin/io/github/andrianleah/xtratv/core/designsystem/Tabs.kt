package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag

/**
 * Mockup component "Tab" in its pill (Browse, channel pages): 68 px chips, the [selected] one light. OK picks a
 * tab. The mockup draws no focused state; focus rings the chip in light so it shows on either. [selectedFocus]
 * focuses the selected chip. Moving into the row with the D-pad lands on the selected chip, not the nearest one.
 */
@Composable
fun Tabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, selectedFocus: FocusRequester? = null) {
    val selectedChip = selectedFocus ?: remember { FocusRequester() }
    Row(
        modifier
            .focusProperties { onEnter = { if (requestedFocusDirection != FocusDirection.Enter) selectedChip.requestFocus() } }
            .focusGroup()
            .background(XtraColors.Toolbar, CircleShape)
            .padding(8.px),
        horizontalArrangement = Arrangement.spacedBy(6.px),
    ) {
        labels.forEachIndexed { index, label ->
            val tag = Modifier.testTag("tab-$index")
            TabChip(label, index == selected, { onSelect(index) }, if (index == selected) tag.focusRequester(selectedChip) else tag)
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(34.px)
    Box(
        modifier
            .height(68.px)
            .background(if (selected) XtraColors.Text else Color.Transparent, shape)
            .then(if (focused) Modifier.border(3.px, if (selected) XtraColors.TwitchPurple else XtraColors.Text, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 28.px),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = XtraType.label(23), color = if (selected) XtraColors.OnLight else XtraColors.Meta, maxLines = 1)
    }
}
