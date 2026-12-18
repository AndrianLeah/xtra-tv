package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage

/**
 * Mockup "Channel — Schedule, the next streams, the first focused": one stream a channel planned, as a row of a group
 * (`row` high, `row-x` in; the group's ends `large` and its inner corners `small`, as [first] and [last] say, as
 * [GroupRow]'s). [time] fills a column a grid card and `grid-column` wide from the row's start, so a row at the page
 * margin has its [title] where the grid's second column starts; a longer time shows whole, on one line, and the title
 * follows it `icon-label` on. After the title, the LIVE badge reading [nowLabel] (the stream under way) or [cancelled]
 * in `on-surface-meta`; at the end, the [category]'s box art ([boxArtUrl]) and its name. The focused row turns into a
 * pill in the channel's focus tones ([colorHex]), its time and title in their text colour, as the channel's tile does;
 * OK presses it.
 */
@Composable
fun ScheduleRow(
    time: String,
    title: String,
    category: String?,
    boxArtUrl: String?,
    nowLabel: String?,
    cancelled: String?,
    colorHex: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = true,
    last: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val space = XtraTheme.space
    val sizes = XtraTheme.size
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pill by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
    val tones = remember(colorHex) { XtraTheme.focus(brandColor(colorHex)) }
    val outside = MaterialTheme.shapes.large.topStart
    val inside = MaterialTheme.shapes.small.topStart
    val container = if (focused) tones.container else colors.surfaceContainer
    val text = if (focused) tones.text else colors.onSurface
    Row(
        modifier
            .fillMaxWidth()
            .height(sizes.row)
            .drawBehind {
                // Every corner rounds toward half the row's height: the pill.
                val round = pill.coerceIn(0f, 1f)
                val full = size.height / 2
                val end = lerp(outside.toPx(size, this), full, round)
                val between = lerp(inside.toPx(size, this), full, round)
                val top = CornerRadius(if (first) end else between)
                val bottom = CornerRadius(if (last) end else between)
                drawOutline(Outline.Rounded(RoundRect(size.toRect(), top, top, bottom, bottom)), container)
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = space.rowX),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // At least the column; a longer time (a 12-hour clock) is never cut: it pushes the title on, `icon-label` after it.
        Text(
            time, style = typography.titleMedium, color = text, maxLines = 1,
            modifier = Modifier.widthIn(min = sizes.cardWidth + space.gridColumn - space.rowX).padding(end = space.iconLabel),
        )
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(space.iconLabel), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = typography.bodyLarge, color = text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (nowLabel != null) LiveBadge(label = nowLabel)
            if (cancelled != null) Text(cancelled, style = typography.bodyLarge, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1)
        }
        if (category != null) {
            Row(
                Modifier.padding(start = space.iconLabel),
                horizontalArrangement = Arrangement.spacedBy(space.iconLabel),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.testTag("schedule-box-art").size(sizes.scheduleBoxArtWidth, sizes.scheduleBoxArtHeight)
                        .clip(MaterialTheme.shapes.extraSmall).background(colors.surfaceContainerLow),
                ) {
                    if (boxArtUrl != null) AsyncImage(boxArtUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Text(category, style = typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
