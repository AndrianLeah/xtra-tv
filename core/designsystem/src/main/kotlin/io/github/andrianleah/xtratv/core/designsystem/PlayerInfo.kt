package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * The streamer's [picture], [name], [meta] line and [title] over the video. The picture is [pictureSize] (88, `pictureMedium`, by default;
 * 112, `pictureLarge`, for a past broadcast or a clip). The name is `headlineSmall` beside the chat; [large], over the video, `headlineLarge`. The [title] is
 * shown under the name when there is one; the optional [badge] stands above the name. [picture] draws itself at the
 * size it is given. Every line is cut with an ellipsis before it can run under what is beside the block.
 *
 * Its widest intrinsic width is what it needs to show the name whole: the picture, the gap and the name on one line. The
 * lines under the name ask for no room of their own, they are cut instead, except the [meta] line when [detailsCount] is
 * on: then the widest is the picture, the gap and the longer of the name and the details line. A past broadcast turns it
 * on, its details being fixed while the screen is open; live leaves it off, its details hold the uptime, which ticks every
 * second and would make the block jump by itself near the threshold.
 */
@Composable
fun PlayerInfo(
    name: String,
    meta: String,
    title: String?,
    picture: @Composable (Dp) -> Unit,
    modifier: Modifier = Modifier,
    badge: @Composable (() -> Unit)? = null,
    large: Boolean = false,
    pictureSize: Dp = XtraTheme.size.pictureMedium,
    detailsCount: Boolean = false,
) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText), verticalAlignment = Alignment.CenterVertically) {
        picture(pictureSize)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardLines)) {
            badge?.invoke()
            Text(name, style = if (large) typography.headlineLarge else typography.headlineSmall, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!title.isNullOrEmpty()) {
                Text(title, style = typography.bodyMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = AsksForNoWidth)
            }
            Text(meta, style = typography.bodySmall, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = if (detailsCount) Modifier else AsksForNoWidth)
        }
    }
}

/** A line cut to the room it is given: measured as it is, but it asks for no width when the block's intrinsic width is measured. */
private data object AsksForNoWidth : ModifierNodeElement<AsksForNoWidthNode>() {
    override fun create() = AsksForNoWidthNode()
    override fun update(node: AsksForNoWidthNode) = Unit
}

private class AsksForNoWidthNode : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = 0
}
