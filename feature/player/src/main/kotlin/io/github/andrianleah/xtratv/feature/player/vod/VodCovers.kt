package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** Mockup "VOD — ended": back to the channel (focused), or watch it again. */
@Composable
internal fun VodEnded(details: VideoDetails?, login: String, onLeave: () -> Unit, onWatchAgain: () -> Unit) {
    val focus = remember { FocusRequester() }
    val video = details?.video
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        StateMessage(
            title = stringResource(R.string.vod_ended_title),
            body = listOfNotNull(video?.title, video?.lengthSeconds?.let { formatDuration(it.toLong()) }).joinToString(" · "),
            content = { StateIcon(DesignR.drawable.ic_video) },
            action = {
                Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel)) {
                    PillButton(stringResource(R.string.vod_back_to, video?.channelName ?: login), onLeave, Modifier.focusRequester(focus))
                    PillButton(stringResource(R.string.vod_watch_again), onWatchAgain)
                }
            },
        )
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** A video that cannot play: subscribers only, or it failed. Back is the only way on. */
@Composable
internal fun VodMessage(icon: Int, title: String, body: String, onLeave: () -> Unit) {
    val focus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        StateMessage(
            title = title, body = body, content = { StateIcon(icon) },
            action = { PillButton(stringResource(R.string.vod_back), onLeave, Modifier.focusRequester(focus)) },
        )
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
