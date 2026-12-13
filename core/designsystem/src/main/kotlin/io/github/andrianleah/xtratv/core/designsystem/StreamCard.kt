package io.github.andrianleah.xtratv.core.designsystem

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import io.github.andrianleah.xtratv.core.model.LiveStream

/**
 * A live channel in a grid (mockup component "Stream card"): a 16:9 preview with viewers and uptime, then avatar,
 * name, title and category. With focus it gains a container and a soft glow in the streamer's colour, which grow
 * around it with an expressive spring, and its avatar turns from a circle into a rounded square.
 * [viewers] and [uptime] come formatted from the caller.
 */
@Composable
fun StreamCard(stream: LiveStream, viewers: String, uptime: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val brand = remember(stream.colorHex) { brandColor(stream.colorHex) }
    val tones = remember(brand) { focusTones(brand) }
    val progress by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    Column(
        modifier
            .size(398.px, 327.px)
            .drawBehind {
                if (progress <= 0f) return@drawBehind
                val inset = 14.px.toPx() * progress
                val topLeft = Offset(-inset, -inset)
                val box = Size(size.width + 2 * inset, size.height + 2 * inset)
                val radius = CornerRadius(38.px.toPx())
                drawIntoCanvas { canvas ->
                    val glow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = tones.container.toArgb()
                        setShadowLayer(56.px.toPx() / 2f, 0f, 0f, brand.copy(alpha = 0.22f * progress).toArgb())
                    }
                    canvas.nativeCanvas.drawRoundRect(
                        topLeft.x, topLeft.y, topLeft.x + box.width, topLeft.y + box.height, radius.x, radius.y, glow,
                    )
                }
                drawRoundRect(tones.container.copy(alpha = progress), topLeft, box, radius)
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(16.px),
    ) {
        Box(Modifier.fillMaxWidth().size(398.px, 224.px).clip(RoundedCornerShape(24.px)).background(XtraColors.Surface)) {
            if (stream.previewUrl != null) {
                AsyncImage(stream.previewUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            PreviewChip(viewers, Modifier.align(Alignment.BottomStart).padding(14.px), dot = true)
            if (uptime.isNotEmpty()) PreviewChip(uptime, Modifier.align(Alignment.BottomEnd).padding(10.px, 14.px))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.px)) {
            Avatar(stream, size = 52, corner = (26f - 17f * progress), brand = brand)
            Column(verticalArrangement = Arrangement.spacedBy(2.px)) {
                Text(stream.displayName, style = XtraType.label(24), color = if (focused) tones.text else XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stream.title, style = XtraType.body(22), color = XtraColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                stream.category?.let { Text(it, style = XtraType.body(22), color = XtraColors.Tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

/** A streamer's avatar, [size] px square with [corner] px corners; the initial on the brand colour until it loads. */
@Composable
fun Avatar(stream: LiveStream, size: Int, corner: Float, brand: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size.px).clip(RoundedCornerShape(corner.px)).background(focusTones(brand).shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(stream.displayName.take(1).uppercase(), style = XtraType.display(size * 32 / 68), color = focusTones(brand).onShape)
        if (stream.avatarUrl != null) {
            AsyncImage(stream.avatarUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
