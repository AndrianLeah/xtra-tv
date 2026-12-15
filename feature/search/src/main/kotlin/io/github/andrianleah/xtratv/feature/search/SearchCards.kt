package io.github.andrianleah.xtratv.feature.search

import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.focusTones
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.ChannelResult

/** Mockup component "Channel result": 210 px wide, picture 120, name, live status; focus tints it in the streamer's colour and gives the picture their shape. */
@Composable
internal fun ChannelResultCard(channel: ChannelResult, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shaped by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "focus")
    val tones = remember(channel.colorHex) { focusTones(brandColor(channel.colorHex)) }
    val locale = LocalConfiguration.current.locales[0]
    Column(
        modifier.width(210.px).testTag(channelKey(channel.login))
            .background(if (focused) tones.container else Color.Transparent, RoundedCornerShape(36.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.px, vertical = 24.px),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.px),
    ) {
        Avatar(channel.displayName, channel.avatarUrl, size = 120, brand = brandColor(channel.colorHex), key = channel.login, shaped = shaped)
        Text(
            channel.displayName, style = XtraType.label(22), color = if (focused) tones.text else XtraColors.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        val viewers = channel.viewers
        Text(
            if (viewers != null) stringResource(R.string.search_live, formatViewers(viewers, locale)) else stringResource(R.string.search_offline),
            style = XtraType.body(20), color = if (viewers != null) Color(0xFFFF6B81) else XtraColors.Tertiary, maxLines = 1,
        )
    }
}
