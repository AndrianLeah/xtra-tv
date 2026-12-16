package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import io.github.andrianleah.xtratv.core.model.LiveStream

/**
 * A live channel in a grid (mockup component "Stream card"): a 16:9 preview with viewers and uptime, then avatar,
 * name, title and category. With focus it gains a container and a soft glow in the streamer's colour, which grow
 * around it with an expressive spring, and its picture turns from a circle into the streamer's own shape.
 * [viewers] and [uptime] come formatted from the caller. 398 × 344 px (`card/stream`: room for a Japanese title).
 */
@Composable
fun StreamCard(stream: LiveStream, viewers: String, uptime: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val brand = remember(stream.colorHex) { brandColor(stream.colorHex) }
    val tones = remember(brand) { XtraTheme.focus(brand) }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val progress by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    Column(
        modifier
            .size(XtraTheme.size.cardWidth, XtraTheme.size.cardStream)
            .focusGlow(progress, tones, brand)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText),
    ) {
        Box(Modifier.size(XtraTheme.size.cardWidth, XtraTheme.size.cardPreview).clip(MaterialTheme.shapes.large).background(colors.surfaceContainerLow)) {
            if (stream.previewUrl != null) {
                AsyncImage(stream.previewUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            PreviewChip(viewers, Modifier.align(Alignment.BottomStart).padding(XtraTheme.space.previewInset), dot = true)
            if (uptime.isNotEmpty()) PreviewChip(uptime, Modifier.align(Alignment.BottomEnd).padding(XtraTheme.space.previewInset))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText)) {
            Avatar(stream.displayName, stream.avatarUrl, size = AVATAR, brand = brand, key = stream.login, shaped = progress)
            Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardLines)) {
                Text(stream.displayName, style = typography.titleSmall, color = if (focused) tones.text else colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stream.title, style = typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                stream.category?.let { Text(it, style = typography.bodySmall, color = colors.outline, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

/** `xtra.size.picture/card` (56 px) in the px [Avatar] is given in. */
private const val AVATAR = 56

/**
 * A streamer's picture, [size] px wide, the initial in their colour until it loads. Round, it turns into the shape of
 * [key] (their login) as [shaped] goes to 1, with a thin edge in their colour: a dark picture would lose its shape on
 * the black page.
 */
@Composable
fun Avatar(displayName: String, avatarUrl: String?, size: Int, brand: Color, modifier: Modifier = Modifier, key: String = displayName, shaped: Float = 1f) =
    Avatar(displayName, avatarUrl, size, brand, shapeIndex(key), modifier, shaped)

/** The same, with a size from `xtra.size` (picture sizes). */
@Composable
fun Avatar(displayName: String, avatarUrl: String?, size: Dp, brand: Color, modifier: Modifier = Modifier, key: String = displayName, shaped: Float = 1f) =
    Avatar(displayName, avatarUrl, (size.value * 2).roundToInt(), brand, shapeIndex(key), modifier, shaped)

/** The same, in the shape [shape] (an index of `shapesOf`) and a size from `xtra.size`. */
@Composable
fun Avatar(displayName: String, avatarUrl: String?, size: Dp, brand: Color, shape: Int, modifier: Modifier = Modifier, shaped: Float = 1f) =
    Avatar(displayName, avatarUrl, (size.value * 2).roundToInt(), brand, shape, modifier, shaped)

@Composable
fun Avatar(displayName: String, avatarUrl: String?, size: Int, brand: Color, shape: Int, modifier: Modifier = Modifier, shaped: Float = 1f) {
    val tones = remember(brand) { XtraTheme.focus(brand) }
    val outline = ownShape(shape, shaped)
    Box(modifier.size(size.px).clip(outline).background(tones.shape), contentAlignment = Alignment.Center) {
        Text(displayName.take(1).uppercase(), style = XtraTheme.type.initial(size.px), color = tones.onShape)
        if (avatarUrl != null) {
            AsyncImage(
                avatarUrl, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding((edge(size) * shaped).coerceAtLeast(0f).px).clip(outline),
            )
        }
    }
}

/** The edge around a picture: 3 px on a card, up to 8 where it is the size of a page's. It is the picture's own outline, part of its shape's drawing, not a length of the page. */
internal fun edge(size: Int): Float = (size / 22f).coerceIn(3f, 8f)
