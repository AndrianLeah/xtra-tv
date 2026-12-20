package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.R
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

/**
 * A video that cannot play: subscribers only, or it failed. Back is the way on, except when [onRetry] is given: then Try
 * again, the design system's, takes the focus (Back still leaves).
 */
@Composable
internal fun VodMessage(icon: Int, title: String, body: String, onLeave: () -> Unit, onRetry: (() -> Unit)? = null) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        FocusedMessage(
            title, icon, body = body,
            action = stringResource(if (onRetry != null) DesignR.string.designsystem_more_retry else R.string.vod_back),
            onAction = onRetry ?: onLeave, actionSize = PillButtonSize.Regular,
        )
    }
}
