package io.github.andrianleah.xtratv.core.designsystem

import coil3.compose.AsyncImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import io.github.andrianleah.xtratv.core.navigation.TopNavPerson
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
fun TopNavigation(
    items: List<TopNavItem>,
    selected: Any,
    onSelect: (TopNavItem) -> Unit,
    modifier: Modifier = Modifier,
    person: TopNavPerson? = null,
    onPerson: () -> Unit = {},
) {
    Row(
        modifier.background(XtraColors.Toolbar, CircleShape).padding(8.px),
        horizontalArrangement = Arrangement.spacedBy(6.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item -> TopNavButton(item, item.route == selected) { onSelect(item) } }
        if (person != null) PersonButton(person, onPerson)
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

/**
 * Mockup "Following — the person's picture in the top bar": the person watching, after the items. Their picture in a
 * circle (the name's first letter until it loads, or without one); focused, a light pill with the picture and the name.
 */
@Composable
private fun PersonButton(person: TopNavPerson, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        Modifier
            .testTag("top-person")
            .height(68.px)
            .background(if (focused) XtraColors.Text else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(34.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(start = 12.px, end = if (focused) 26.px else 12.px),
        horizontalArrangement = Arrangement.spacedBy(12.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.px).clip(CircleShape).background(XtraColors.TwitchPurple), contentAlignment = Alignment.Center) {
            Text(person.name.take(1).uppercase(), style = XtraType.display(22), color = XtraColors.Text)
            if (person.pictureUrl != null) {
                AsyncImage(person.pictureUrl, contentDescription = person.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        if (focused) Text(person.name, style = XtraType.label(23), color = XtraColors.OnLight, maxLines = 1)
    }
}
