package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource

/** The red LIVE badge of the player and the channel page; [label] says something else in it, as the schedule's "Now". */
@Composable
fun LiveBadge(modifier: Modifier = Modifier, label: String = stringResource(R.string.designsystem_live)) {
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = XtraTheme.colors.onVideo,
        modifier = modifier.testTag("live-badge").height(XtraTheme.size.liveBadge).background(XtraTheme.colors.live, MaterialTheme.shapes.small).padding(horizontal = XtraTheme.space.chipX).wrapContentHeight(Alignment.CenterVertically),
    )
}

/** A small rounded chip over the video, with an optional status dot (the "ad skipped" chip). */
@Composable
fun OverlayChip(text: String, modifier: Modifier = Modifier, dotColor: Color? = null) {
    Row(
        modifier.testTag("overlay-chip").background(MaterialTheme.colorScheme.surfaceContainer, CircleShape).padding(horizontal = XtraTheme.space.overlayChipX, vertical = XtraTheme.space.overlayChipY),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.chipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) Box(Modifier.size(XtraTheme.size.dot).background(dotColor, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1)
    }
}

/** A chip on a stream preview: viewers (with the red dot) or uptime. */
@Composable
fun PreviewChip(text: String, modifier: Modifier = Modifier, dot: Boolean = false) {
    Row(
        modifier.background(XtraTheme.colors.previewScrim, MaterialTheme.shapes.small).padding(horizontal = XtraTheme.space.chipX, vertical = XtraTheme.space.chipY),
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.chipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) Box(Modifier.size(XtraTheme.size.dot).background(XtraTheme.colors.viewerDot, CircleShape))
        Text(text, style = MaterialTheme.typography.labelSmall, color = XtraTheme.colors.onVideo, maxLines = 1)
    }
}
