package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

/**
 * The streamer's [picture], [name], [meta] line and [title] over the video. The picture is [pictureSize] (88, `pictureMedium`, by default;
 * 112, `pictureLarge`, for a past broadcast or a clip). The name is `headlineSmall` beside the chat; [large], over the video, `headlineLarge`. The [title] is
 * shown under the name when there is one; the optional [badge] stands above the name. [picture] draws itself at the
 * size it is given. Every line is cut with an ellipsis before it can run under what is beside the block.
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
) {
    val typography = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText), verticalAlignment = Alignment.CenterVertically) {
        picture(pictureSize)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardLines)) {
            badge?.invoke()
            Text(name, style = if (large) typography.headlineLarge else typography.headlineSmall, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!title.isNullOrEmpty()) {
                Text(title, style = typography.bodyMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(meta, style = typography.bodySmall, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
