package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.shared.OnDemandEnded
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** Mockup "Past broadcast — ended": back to the channel (focused), or watch it again. */
@Composable
internal fun VodEnded(details: VideoDetails?, login: String, onLeave: () -> Unit, onWatchAgain: () -> Unit) {
    val video = details?.video
    OnDemandEnded(
        DesignR.drawable.ic_video, stringResource(R.string.vod_ended_title),
        listOfNotNull(video?.title, video?.lengthSeconds?.let { formatDuration(it.toLong()) }).joinToString(" · "),
        first = stringResource(R.string.vod_back_to, video?.channelName ?: login) to onLeave,
        second = stringResource(R.string.vod_watch_again) to onWatchAgain,
    )
}
