package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag

/**
 * Mockup "Channel — live"'s tabs, a connected group (Browse, channel pages): 72 px, the [selected] one light and round,
 * the others tight towards their neighbours. OK picks a tab. Focus rings the tab, so it shows on either. [selectedFocus]
 * focuses the selected chip. Moving into the row with the D-pad lands on the selected chip, not the nearest one.
 */
@Composable
fun Tabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, selectedFocus: FocusRequester? = null) {
    val selectedChip = selectedFocus ?: remember { FocusRequester() }
    Row(
        modifier
            .focusProperties { onEnter = { if (requestedFocusDirection != FocusDirection.Enter) selectedChip.requestFocus() } }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.px),
    ) {
        labels.forEachIndexed { index, label ->
            val tag = Modifier.testTag("tab-$index")
            TabChip(label, index == selected, index == 0, index == labels.lastIndex, { onSelect(index) }, if (index == selected) tag.focusRequester(selectedChip) else tag)
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, first: Boolean, last: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val round by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
    val shape = groupShape(first, last, outside = 36f, round)
    Box(
        modifier
            .height(72.px)
            .background(if (selected) XtraColors.Text else XtraColors.GroupButton, shape)
            .then(if (focused) Modifier.border(3.px, if (selected) XtraColors.Accent else XtraColors.Text, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 40.px),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = XtraType.label(23), color = if (selected) XtraColors.OnLight else XtraColors.ChipText, maxLines = 1)
    }
}
