package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage

/**
 * A past broadcast or a clip in a grid (mockup component "Video card", 398×299): a 16:9 preview with its age
 * bottom-left and its length bottom-right, the share already [watched] as a purple bar along the bottom, then the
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
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val brand = remember(brandHex) { brandColor(brandHex) }
    val tones = remember(brand) { focusTones(brand) }
    val progress by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    Column(
        modifier
            .size(398.px, 299.px)
            .focusGlow(progress, tones, brand)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(16.px),
    ) {
        Box(Modifier.size(398.px, 224.px).clip(RoundedCornerShape(24.px)).background(XtraColors.Surface)) {
            if (previewUrl != null) {
                AsyncImage(previewUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (age != null) PreviewChip(age, Modifier.align(Alignment.BottomStart).padding(14.px))
            PreviewChip(duration, Modifier.align(Alignment.BottomEnd).padding(end = 16.px, bottom = 14.px))
            if (watched != null && watched > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(6.px).background(Color.White.copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxWidth(watched.coerceIn(0f, 1f)).fillMaxHeight().background(XtraColors.Watched))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.px)) {
            Text(title, style = XtraType.label(24), color = if (focused) tones.text else XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = XtraType.body(20), color = if (focused) tones.text.copy(alpha = 0.72f) else XtraColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
