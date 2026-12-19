package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.tileGlow
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** The streams before and after this one in the list it was opened from, and what pressing an arrow does. */
internal data class ZapArrowsState(val previous: ZapEntry? = null, val next: ZapEntry? = null, val onZap: (ZapDirection) -> Unit = {})

/**
 * An arrow on each side that leads somewhere, halfway up the screen: [start] and [end] are how far in from the screen's
 * edges they stand. A stream changes only when one is pressed (mockups "Player — arrows with the controls", "Player — stream ended, arrows").
 */
@Composable
internal fun BoxScope.ZapArrows(state: ZapArrowsState, start: Dp, end: Dp) {
    state.previous?.let { Arrow(it, ZapDirection.Previous, state.onZap, Modifier.align(Alignment.CenterStart).absoluteOffset(x = start)) }
    state.next?.let { Arrow(it, ZapDirection.Next, state.onZap, Modifier.align(Alignment.CenterEnd).padding(end = end)) }
}

@Composable
private fun Arrow(entry: ZapEntry, direction: ZapDirection, onZap: (ZapDirection) -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val previous = direction == ZapDirection.Previous
    val colors = MaterialTheme.colorScheme
    val space = XtraTheme.space
    val description = stringResource(if (previous) R.string.zap_previous else R.string.zap_next, entry.displayName)
    val chevron: @Composable () -> Unit = {
        Icon(
            painterResource(DesignR.drawable.ic_chevron), contentDescription = null, tint = if (focused) colors.inverseOnSurface else colors.onSurface,
            modifier = Modifier.size(XtraTheme.size.iconMedium).scale(if (previous) -1f else 1f, 1f),
        )
    }
    val avatar: @Composable () -> Unit = { Avatar(entry.displayName, entry.avatarUrl, size = XtraTheme.size.pictureSmall, brand = brandColor(null), key = entry.login) }
    val name: @Composable () -> Unit = {
        Text(
            entry.displayName, style = MaterialTheme.typography.titleSmall, color = if (focused) colors.inverseOnSurface else colors.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = XtraTheme.size.zapName),
        )
    }
    Row(
        modifier
            .height(XtraTheme.size.zapHeight)
            .background(if (focused) colors.inverseSurface else colors.surfaceContainerLow, CircleShape)
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, onClick = { onZap(direction) })
            .padding(start = if (previous) space.zapEdge else space.zapEnd, end = if (previous) space.zapEnd else space.zapEdge),
        horizontalArrangement = Arrangement.spacedBy(space.iconLabel),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The chevron sits close to its picture; the picture and the name a label's gap apart.
        if (previous) {
            Row(horizontalArrangement = Arrangement.spacedBy(space.zapGap), verticalAlignment = Alignment.CenterVertically) { chevron(); avatar() }
            name()
        } else {
            name()
            Row(horizontalArrangement = Arrangement.spacedBy(space.zapGap), verticalAlignment = Alignment.CenterVertically) { avatar(); chevron() }
        }
    }
}

/**
 * One of the two streams to go on with when this one has ended: their picture in its shape, their name and, under it, what
 * they stream and to how many ("Just Chatting · 1.2K", the count as the cards write it, as far as it is known). Focused, it
 * has the cards' glow around its container (frame 49). At least `neighbour/width` wide, it grows with the name up to `neighbour/max-width`.
 */
@Composable
internal fun Neighbour(entry: ZapEntry, direction: ZapDirection, onZap: (ZapDirection) -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(if (direction == ZapDirection.Previous) R.string.zap_previous else R.string.zap_next, entry.displayName)
    NeighbourPill(entry, streams(entry), description, { onZap(direction) }, modifier)
}

/** The channel this stream's raid went to, first on its end screen: the same, its meta "Raid · Forza Horizon 5 · 1.1K". */
@Composable
internal fun RaidedNeighbour(entry: ZapEntry, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val streams = streams(entry)
    NeighbourPill(entry, if (streams.isEmpty()) "" else stringResource(R.string.raid_meta, streams), description = null, onOpen, modifier)
}

/** What [entry] streams and to how many, as far as it is known: "Just Chatting · 1.2K". */
@Composable
private fun streams(entry: ZapEntry): String {
    val locale = LocalConfiguration.current.locales[0]
    return categoryAndViewers(entry.category, entry.viewers?.let { formatViewers(it, locale) })
}

/** A channel's [category] and its [viewers], as the caller writes them, as far as each is known: "Forza Horizon 5 · 1.1K viewers". */
internal fun categoryAndViewers(category: String?, viewers: String?): String = listOfNotNull(category, viewers).joinToString(" · ")

/** A neighbour's look: [meta] under the name when there is one; [description], when given, says where it leads. */
@Composable
private fun NeighbourPill(entry: ZapEntry, meta: String, description: String?, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .widthIn(min = XtraTheme.size.neighbourWidth, max = XtraTheme.size.neighbourMaxWidth)
            .height(XtraTheme.size.neighbourHeight)
            .then(if (focused) Modifier.tileGlow(colors.primaryContainer, colors.inversePrimary, CircleShape) else Modifier)
            .background(if (focused) colors.primaryContainer else colors.surfaceContainer, CircleShape)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = XtraTheme.space.neighbourX),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.neighbourGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(entry.displayName, entry.avatarUrl, size = XtraTheme.size.pictureMedium, brand = brandColor(null), key = entry.login)
        Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardLines)) {
            Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
