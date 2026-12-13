package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** Mockup "VOD — ended": back to the channel (focused), or watch it again. */
@Composable
internal fun VodEnded(details: VideoDetails?, login: String, onLeave: () -> Unit, onWatchAgain: () -> Unit) {
    val focus = remember { FocusRequester() }
    val video = details?.video
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        StateMessage(
            DesignR.drawable.ic_video,
            stringResource(R.string.vod_ended_title),
            listOfNotNull(video?.title, video?.lengthSeconds?.let { formatDuration(it.toLong()) }).joinToString(" · "),
            Modifier.absoluteOffset(460.px, 330.px),
        ) {
            PillButton(stringResource(R.string.vod_back_to, video?.channelName ?: login), onLeave, Modifier.focusRequester(focus), unfocusedColor = XtraColors.ButtonOnSurface)
            PillButton(stringResource(R.string.vod_watch_again), onWatchAgain, unfocusedColor = XtraColors.ButtonOnSurface)
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** A video that cannot play: subscribers only, or it failed. Back is the only way on. */
@Composable
internal fun VodMessage(icon: Int, title: String, body: String, onLeave: () -> Unit) {
    val focus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        StateMessage(icon, title, body, Modifier.absoluteOffset(460.px, 330.px)) {
            PillButton(stringResource(R.string.vod_back), onLeave, Modifier.focusRequester(focus), unfocusedColor = XtraColors.ButtonOnSurface)
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
