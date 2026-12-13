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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.navigation.TopNavItem

/**
 * The top navigation pill (mockup component "Toolbar"): icons only, except the focused item, which turns light
 * and shows its label. [selected] is the current screen's route; its icon stays bright.
 */
@Composable
fun TopNavigation(items: List<TopNavItem>, selected: Any, onSelect: (TopNavItem) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.background(XtraColors.Toolbar, CircleShape).padding(8.px),
        horizontalArrangement = Arrangement.spacedBy(6.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item -> TopNavButton(item, item.route == selected) { onSelect(item) } }
    }
}

@Composable
private fun TopNavButton(item: TopNavItem, selected: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val label = stringResource(item.label)
    Row(
        Modifier
            .height(68.px)
            .background(if (focused) XtraColors.Text else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(34.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(start = if (focused) 22.px else 19.px, end = if (focused) 26.px else 19.px),
        horizontalArrangement = Arrangement.spacedBy(12.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = when {
            focused -> XtraColors.OnLight
            selected -> XtraColors.Text
            else -> XtraColors.Meta
        }
        Icon(painterResource(item.icon), contentDescription = label, tint = tint, modifier = Modifier.size(30.px))
        if (focused) Text(label, style = XtraType.label(23), color = XtraColors.OnLight, maxLines = 1)
    }
}
