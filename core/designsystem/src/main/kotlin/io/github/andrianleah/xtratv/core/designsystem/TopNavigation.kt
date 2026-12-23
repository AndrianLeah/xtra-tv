package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.TopNavPerson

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
    // Up (or any move) from a screen enters the bar on the item of that screen, always, not on whichever item is nearest to the control it leaves.
    val own = remember { FocusRequester() }
    Row(
        modifier.background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape).padding(XtraTheme.space.navPadding)
            .focusProperties {
                onEnter = { if (requestedFocusDirection != FocusDirection.Enter && items.any { it.route == selected }) own.requestFocus() }
            }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val isOwn = item.route == selected
            TopNavButton(item, isOwn, if (isOwn) Modifier.focusRequester(own) else Modifier) { onSelect(item) }
        }
        if (person != null) PersonButton(person, onPerson)
    }
}

/**
 * The top navigation of a screen that has one (Browse, Following, Search, Settings), as the shell built it
 * ([LocalTopNav]): its items with [route], the screen's own, selected, and the person after them. Nothing until the
 * shell has items.
 */
@Composable
fun TopNavigationBar(route: Route) {
    val topNav = LocalTopNav.current
    if (topNav.items.isNotEmpty()) {
        TopNavigation(topNav.items, route, { topNav.navigate(it.route) }, person = topNav.person, onPerson = topNav.onPerson)
    }
}

@Composable
private fun TopNavButton(item: TopNavItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val label = stringResource(item.label)
    val colors = MaterialTheme.colorScheme
    val size = XtraTheme.size
    Row(
        modifier
            .height(size.navItem)
            .background(if (focused) colors.inverseSurface else Color.Transparent, CircleShape)
            .semantics {
                this.selected = selected
                role = Role.Tab
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            // The icon sits in the middle of a square item, and keeps its place when the label comes.
            .padding(start = (size.navItem - size.iconMedium) / 2, end = if (focused) XtraTheme.space.buttonCompact else (size.navItem - size.iconMedium) / 2),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = when {
            focused -> colors.inverseOnSurface
            selected -> colors.onSurface
            else -> XtraTheme.colors.onSurfaceMeta
        }
        Icon(painterResource(item.icon), contentDescription = label, tint = tint, modifier = Modifier.size(size.iconMedium))
        // Read once: the icon already has this name.
        if (focused) Text(label, Modifier.semantics { hideFromAccessibility() }, style = MaterialTheme.typography.labelLarge, color = colors.inverseOnSurface, maxLines = 1)
    }
}

/**
 * Mockup "Following — the person's picture in the top bar": the person watching, after the items. Their picture in a
 * circle in their own colour (the name's first letter until it loads, or without one); focused, a light pill with the
 * picture and the name.
 */
@Composable
private fun PersonButton(person: TopNavPerson, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val size = XtraTheme.size
    val own = XtraTheme.colors.people.let { it[person.colourIndex.mod(it.size)] }
    Row(
        Modifier
            .testTag("top-person")
            .height(size.navItem)
            .background(if (focused) colors.inverseSurface else Color.Transparent, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(start = (size.navItem - size.pictureNav) / 2, end = if (focused) XtraTheme.space.buttonCompact else (size.navItem - size.pictureNav) / 2),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(size.pictureNav).clip(CircleShape).background(own), contentAlignment = Alignment.Center) {
            Text(person.name.take(1).uppercase(), style = XtraTheme.type.initial(size.pictureNav), color = XtraTheme.focus(own).onShape)
            if (person.pictureUrl != null) {
                AsyncImage(person.pictureUrl, contentDescription = person.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        if (focused) Text(person.name, style = MaterialTheme.typography.labelLarge, color = colors.inverseOnSurface, maxLines = 1)
    }
}
