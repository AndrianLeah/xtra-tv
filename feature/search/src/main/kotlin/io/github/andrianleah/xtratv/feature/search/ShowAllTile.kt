package io.github.andrianleah.xtratv.feature.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.focusGlow
import io.github.andrianleah.xtratv.core.designsystem.ownShape
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** A group's name: the label over its row, and the line under its Show all. */
internal val SearchGroup.label: Int
    get() = when (this) {
        SearchGroup.Channels -> R.string.search_channels
        SearchGroup.Categories -> R.string.search_categories
        SearchGroup.Videos -> R.string.search_videos
    }

/**
 * Mockups "Search — results…": Show all, the last place of a group's row when the group continues. A tile of the row's own
 * size with the chevron where the picture would be, "Show all" and the group's name, focused as the row's tiles are (a
 * channel tile's container and shape, a box art's ring, a video card's glow), in the app's own tones.
 */
@Composable
internal fun ShowAllTile(group: SearchGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(group.label)
    when (group) {
        SearchGroup.Channels -> ChannelShowAll(name, allKey(group), onClick, modifier)
        SearchGroup.Categories -> CategoryShowAll(name, onClick, modifier)
        SearchGroup.Videos -> VideoShowAll(name, onClick, modifier)
    }
}

/** As a [io.github.andrianleah.xtratv.core.designsystem.ChannelTile]: the chevron in the picture's place, which takes its shape on focus. */
@Composable
private fun ChannelShowAll(name: String, key: String, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shaped by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    val space = XtraTheme.space
    val size = XtraTheme.size
    val text = if (focused) AccentTones.text else MaterialTheme.colorScheme.onSurface
    Column(
        modifier.width(size.result)
            .background(if (focused) AccentTones.container else Color.Transparent, MaterialTheme.shapes.largeIncreased)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = space.resultX, vertical = space.resultY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(space.resultGap),
    ) {
        Box(
            Modifier.size(size.pictureLarge).clip(ownShape(key, shaped))
                .background(if (focused) AccentTones.shape else MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Chevron(if (focused) AccentTones.onShape else XtraTheme.colors.onSurfaceMeta)
        }
        Text(
            stringResource(R.string.search_show_all), style = MaterialTheme.typography.labelMedium, color = text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        Text(
            name, style = MaterialTheme.typography.bodySmall, color = if (focused) AccentTones.text else XtraTheme.colors.onSurfaceMeta,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** As a [io.github.andrianleah.xtratv.core.designsystem.CategoryCard]: the chevron on an empty box art, framed in the accent on focus. */
@Composable
private fun CategoryShowAll(name: String, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val size = XtraTheme.size
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Column(
        modifier.width(size.categoryWidth).clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText),
    ) {
        Box(
            Modifier.size(size.categoryWidth, size.categoryHeight).clip(shape).background(colors.surfaceContainerHighest)
                .then(if (focused) Modifier.border(size.focusRing, colors.primary, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Chevron(XtraTheme.colors.onSurfaceMeta)
        }
        Text(
            stringResource(R.string.search_show_all), style = MaterialTheme.typography.labelMedium,
            color = if (focused) colors.onPrimaryContainer else colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(name, style = MaterialTheme.typography.bodySmall, color = colors.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** As a [io.github.andrianleah.xtratv.core.designsystem.VideoCard]: the chevron on an empty preview, the card's container growing around it on focus. */
@Composable
private fun VideoShowAll(name: String, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val progress by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    val size = XtraTheme.size
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.size(size.cardWidth, size.cardVideo)
            .focusGlow(progress, AccentTones, XtraTheme.palette.primaryKey)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText),
    ) {
        Box(
            Modifier.size(size.cardWidth, size.cardPreview).clip(MaterialTheme.shapes.large).background(colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Chevron(XtraTheme.colors.onSurfaceMeta)
        }
        Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardLines)) {
            Text(
                stringResource(R.string.search_show_all), style = MaterialTheme.typography.titleSmall,
                color = if (focused) AccentTones.text else colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(name, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Chevron(tint: Color) {
    Icon(painterResource(DesignR.drawable.ic_chevron), contentDescription = null, tint = tint, modifier = Modifier.size(XtraTheme.size.iconLarge))
}
