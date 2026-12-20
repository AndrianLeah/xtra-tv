package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.Video
import java.time.Instant

/**
 * A past broadcast or a clip in a grid (mockup component "Video card", 398 × 302: `card/video`): a 16:9 preview with its age
 * bottom-left and its length bottom-right, the share already [watched] as a bar in the accent along the bottom, then the
 * title and [meta]. Focus grows the same container as a stream card's, in the channel's colour.
 */
@Composable
fun VideoCard(
    title: String,
    meta: String,
    previewUrl: String?,
    duration: String,
    age: String?,
    watched: Float?,
    brandHex: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VideoCardFrame(title, meta, brandHex, onClick, modifier) {
        if (previewUrl != null) {
            AsyncImage(previewUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (age != null) PreviewChip(age, Modifier.align(Alignment.BottomStart).padding(XtraTheme.space.previewInset))
        PreviewChip(duration, Modifier.align(Alignment.BottomEnd).padding(XtraTheme.space.previewInset))
        if (watched != null && watched > 0f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(XtraTheme.size.cardWatched).background(XtraTheme.colors.track)) {
                Box(Modifier.fillMaxWidth(watched.coerceIn(0f, 1f)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

/** A [video] as a card: its title, preview, length and age (as of [now]); the caller builds [meta]. */
@Composable
fun VideoCard(
    video: Video,
    meta: String,
    now: Instant,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    watched: Float? = null,
    brandHex: String? = null,
) {
    VideoCard(
        title = video.title, meta = meta, previewUrl = video.previewUrl, duration = formatDuration(video.lengthSeconds.toLong()),
        age = ageText(video.createdAt, now), watched = watched, brandHex = brandHex, onClick = onClick, modifier = modifier,
    )
}

/** A [clip] as a card: its title, thumbnail and length, and its age as of [now] (a list that shows no age passes null); the caller builds [meta]. A clip has no watched bar. */
@Composable
fun VideoCard(
    clip: Clip,
    meta: String,
    now: Instant?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    brandHex: String? = null,
) {
    VideoCard(
        title = clip.title, meta = meta, previewUrl = clip.thumbnailUrl, duration = formatDuration(clip.durationSeconds.toLong()),
        age = now?.let { ageText(clip.createdAt, it) }, watched = null, brandHex = brandHex, onClick = onClick, modifier = modifier,
    )
}

/** Show all at the end of a row of [VideoCard]s: the card in the app's own tones, the chevron for a preview, [label] ("Show all") for the title and [group] (the group's name) for the meta. */
@Composable
fun VideoCardShowAll(label: String, group: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    VideoCardFrame(label, group, brandHex = null, onClick, modifier) { ShowAllPicture() }
}

/** The card around its [preview]: the preview's place, then [title] and [meta]; focus grows the container in [brandHex]'s tones. */
@Composable
private fun VideoCardFrame(
    title: String,
    meta: String,
    brandHex: String?,
    onClick: () -> Unit,
    modifier: Modifier,
    preview: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val brand = remember(brandHex) { brandColor(brandHex) }
    val tones = remember(brand) { XtraTheme.focus(brand) }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val progress by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    Column(
        modifier
            .size(XtraTheme.size.cardWidth, XtraTheme.size.cardVideo)
            .focusGlow(progress, tones, brand)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText),
    ) {
        Box(Modifier.size(XtraTheme.size.cardWidth, XtraTheme.size.cardPreview).clip(MaterialTheme.shapes.large).background(colors.surfaceContainerLow), content = preview)
        Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardLines)) {
            CardLine(title, typography.titleSmall, if (focused) tones.text else colors.onSurface)
            CardLine(meta, typography.bodySmall, colors.onSurfaceVariant)
        }
    }
}

/**
 * One line of a card's text in a slot as tall as its style's line height. A Japanese or Chinese line is taller than that
 * (the fallback font's own height), and a [Text] given less room than it needs clips its last line: here the line is
 * measured whole and anchored to the slot's bottom, so the extra grows upward into the gap above and the card keeps its 398 × 302.
 */
@Composable
private fun CardLine(text: String, style: TextStyle, color: Color) {
    val slot = with(LocalDensity.current) { style.lineHeight.toDp() }
    Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.height(slot).wrapContentHeight(Alignment.Bottom, unbounded = true))
}
