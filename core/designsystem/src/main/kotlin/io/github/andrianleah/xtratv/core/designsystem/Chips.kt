package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource

/** The red LIVE badge of the player. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.designsystem_live),
        style = XtraType.bold(20),
        color = Color.White,
        modifier = modifier.testTag("live-badge").background(XtraColors.Live, RoundedCornerShape(10.px)).padding(horizontal = 14.px, vertical = 6.px),
    )
}

/** A small rounded chip over the video, with an optional status dot (the "ad skipped" chip). */
@Composable
fun OverlayChip(text: String, modifier: Modifier = Modifier, dotColor: Color? = null) {
    Row(
        modifier.background(XtraColors.Chip, CircleShape).padding(horizontal = 18.px, vertical = 10.px),
        horizontalArrangement = Arrangement.spacedBy(10.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) Box(Modifier.size(10.px).background(dotColor, CircleShape))
        Text(text, style = XtraType.label(20), color = XtraColors.ChipText, maxLines = 1)
    }
}

/** A chip on a stream preview: viewers (with the red dot) or uptime. */
@Composable
fun PreviewChip(text: String, modifier: Modifier = Modifier, dot: Boolean = false) {
    Row(
        modifier.background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(10.px)).padding(horizontal = 10.px, vertical = 4.px),
        horizontalArrangement = Arrangement.spacedBy(8.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) Box(Modifier.size(10.px).background(XtraColors.ViewerDot, CircleShape))
        Text(text, style = XtraType.label(18), color = Color.White, maxLines = 1)
    }
}
