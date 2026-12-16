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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag

/**
 * Mockup "Channel — live"'s tabs, a connected group (Browse, channel pages): `tab` high, the [selected] one light and round,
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
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group),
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
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // The group's inner corners are md.sys.shape.corner.medium, in the px groupShape is given in (two to a dp).
    val inside = with(density) { MaterialTheme.shapes.medium.topStart.toPx(Size.Zero, density) / density.density * 2f }
    val shape = groupShape(first, last, outside = XtraTheme.size.tab.value, round, inside)
    Box(
        modifier
            .height(XtraTheme.size.tab)
            .background(if (selected) colors.inverseSurface else colors.secondaryContainer, shape)
            .then(if (focused) Modifier.border(XtraTheme.size.focusRing, if (selected) colors.inversePrimary else colors.onSurface, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = XtraTheme.space.tabX),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) colors.inverseOnSurface else colors.onSecondaryContainer, maxLines = 1)
    }
}
