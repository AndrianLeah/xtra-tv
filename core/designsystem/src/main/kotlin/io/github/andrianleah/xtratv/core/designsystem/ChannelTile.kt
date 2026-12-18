package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * Mockup component "ChannelTile": `result` wide, the picture at `picture/large`, the name and a one-line [status] (in `live-text` when [live],
 * else `on-surface-meta`, cut with an ellipsis); focus tints it in the streamer's colour ([colorHex]), writes the name and the status in the
 * focus text, and gives the picture their shape ([key] picks it). Callers pass their test tag and focus modifiers in [modifier].
 */
@Composable
fun ChannelTile(
    name: String, avatarUrl: String?, colorHex: String?, key: String, status: String, live: Boolean,
    onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    ChannelTileFrame(name, status, live, colorHex, onClick, modifier) { _, shaped, _ ->
        Avatar(name, avatarUrl, size = XtraTheme.size.pictureLarge, brand = brandColor(colorHex), key = key, shaped = shaped)
    }
}

/**
 * Show all at the end of a row of [ChannelTile]s: the tile in the app's own tones, with [label] ("Show all") and [group] (the
 * group's name) in the name's and the status' places, and the chevron in the picture's: on `surface-container-highest` at
 * rest, in the focus shape's tone and [key]'s shape on focus, as a picture.
 */
@Composable
fun ChannelTileShowAll(label: String, group: String, key: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ChannelTileFrame(label, group, live = false, colorHex = null, onClick, modifier) { tones, shaped, focused ->
        Box(
            Modifier.size(XtraTheme.size.pictureLarge).clip(ownShape(key, shaped))
                .background(if (focused) tones.shape else MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            ShowAllChevron(if (focused) tones.onShape else XtraTheme.colors.onSurfaceMeta)
        }
    }
}

/** The tile around its [picture], which is told the focus [FocusTones], how far its shape has grown and whether the tile is focused. */
@Composable
private fun ChannelTileFrame(
    name: String, status: String, live: Boolean, colorHex: String?, onClick: () -> Unit, modifier: Modifier,
    picture: @Composable (tones: FocusTones, shaped: Float, focused: Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shaped by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    val tones = remember(colorHex) { XtraTheme.focus(brandColor(colorHex)) }
    val space = XtraTheme.space
    Column(
        modifier.width(XtraTheme.size.result)
            .background(if (focused) tones.container else Color.Transparent, MaterialTheme.shapes.largeIncreased)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = space.resultX, vertical = space.resultY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(space.resultGap),
    ) {
        picture(tones, shaped, focused)
        Text(
            name, style = MaterialTheme.typography.labelMedium, color = if (focused) tones.text else MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        Text(
            status, style = MaterialTheme.typography.bodySmall,
            color = when {
                focused -> tones.text
                live -> XtraTheme.colors.liveText
                else -> XtraTheme.colors.onSurfaceMeta
            },
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A [ChannelTile] while its list loads: a picture circle and two bars in the dark placeholder tone, no animation (OLED). */
@Composable
fun ChannelTileSkeleton(modifier: Modifier = Modifier) {
    val space = XtraTheme.space
    val size = XtraTheme.size
    val colors = MaterialTheme.colorScheme
    val text = size.result - space.resultX * 2
    Column(
        modifier.width(size.result).padding(horizontal = space.resultX, vertical = space.resultY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(space.resultGap),
    ) {
        Box(Modifier.size(size.pictureLarge).background(colors.surfaceContainerLow, CircleShape))
        Box(Modifier.width(text).height(size.cardSkeletonLine).background(colors.surfaceContainerLow, MaterialTheme.shapes.small))
        Box(Modifier.width(text / 2).height(size.cardSkeletonLine).background(colors.surfaceContainerLow, MaterialTheme.shapes.small))
    }
}
