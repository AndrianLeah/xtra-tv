package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** The streams before and after this one in the list it was opened from, and what pressing an arrow does. */
internal data class ZapArrowsState(val previous: ZapEntry? = null, val next: ZapEntry? = null, val onZap: (ZapDirection) -> Unit = {})

/**
 * An arrow on each side that leads somewhere, halfway up the screen: [left] and [right] are where they start and end.
 * A stream changes only when one is pressed (mockups "Player — arrows with the controls", "Player — stream ended, arrows").
 */
@Composable
internal fun BoxScope.ZapArrows(state: ZapArrowsState, left: Int, right: Int) {
    val top = (1080 - HEIGHT) / 2
    state.previous?.let { Arrow(it, ZapDirection.Previous, state.onZap, Modifier.absoluteOffset(left.px, top.px)) }
    state.next?.let {
        Arrow(it, ZapDirection.Next, state.onZap, Modifier.align(Alignment.TopEnd).padding(top = top.px, end = (1920 - right).px))
    }
}

@Composable
private fun Arrow(entry: ZapEntry, direction: ZapDirection, onZap: (ZapDirection) -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val previous = direction == ZapDirection.Previous
    val description = stringResource(if (previous) R.string.zap_previous else R.string.zap_next, entry.displayName)
    val chevron: @Composable () -> Unit = {
        Box(Modifier.size(11.px, 18.px), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(DesignR.drawable.ic_chevron), contentDescription = null, tint = if (focused) XtraColors.OnLight else XtraColors.Meta,
                modifier = Modifier.requiredSize(36.px).scale(if (previous) -1f else 1f, 1f),
            )
        }
    }
    val avatar: @Composable () -> Unit = { Avatar(entry.displayName, entry.avatarUrl, size = 56, brand = brandColor(null), key = entry.login) }
    val name: @Composable () -> Unit = {
        Text(
            entry.displayName, style = XtraType.label(24), color = if (focused) XtraColors.OnLight else XtraColors.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 260.px),
        )
    }
    Row(
        modifier
            .height(HEIGHT.px)
            .background(if (focused) XtraColors.Text else XtraColors.Toolbar, CircleShape)
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, onClick = { onZap(direction) })
            .padding(start = if (previous) 16.px else 26.px, end = if (previous) 26.px else 16.px),
        horizontalArrangement = Arrangement.spacedBy(14.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (previous) { chevron(); avatar(); name() } else { name(); avatar(); chevron() }
    }
}

private const val HEIGHT = 76

/** One of the two streams to go on with when this one has ended: their picture in its shape, larger, and their name. */
@Composable
internal fun Neighbour(entry: ZapEntry, direction: ZapDirection, onZap: (ZapDirection) -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val description = stringResource(if (direction == ZapDirection.Previous) R.string.zap_previous else R.string.zap_next, entry.displayName)
    Row(
        modifier
            .height(132.px)
            .widthIn(min = 380.px)
            .background(if (focused) XtraColors.Text else XtraColors.GroupRow, CircleShape)
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, onClick = { onZap(direction) })
            .padding(start = 20.px, end = 48.px),
        horizontalArrangement = Arrangement.spacedBy(24.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(entry.displayName, entry.avatarUrl, size = 96, brand = brandColor(null), key = entry.login)
        Text(
            entry.displayName, style = XtraType.label(32), color = if (focused) XtraColors.OnLight else XtraColors.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 420.px),
        )
    }
}
