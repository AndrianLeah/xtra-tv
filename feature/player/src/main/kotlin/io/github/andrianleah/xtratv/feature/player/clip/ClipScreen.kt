package io.github.andrianleah.xtratv.feature.player.clip

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.ButtonGroup
import io.github.andrianleah.xtratv.core.designsystem.GroupButton
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.shared.BottomScrim
import io.github.andrianleah.xtratv.feature.player.shared.OnDemandEnded
import io.github.andrianleah.xtratv.feature.player.shared.OnDemandInfoPanel
import io.github.andrianleah.xtratv.feature.player.shared.Opening
import io.github.andrianleah.xtratv.feature.player.shared.OverInfo
import io.github.andrianleah.xtratv.feature.player.shared.Panel
import io.github.andrianleah.xtratv.feature.player.shared.PlaybackTime
import io.github.andrianleah.xtratv.feature.player.shared.PlayerRoot
import io.github.andrianleah.xtratv.feature.player.shared.PlayerSurface
import io.github.andrianleah.xtratv.feature.player.shared.SeekRow
import io.github.andrianleah.xtratv.feature.player.shared.SpeedPanel
import io.github.andrianleah.xtratv.feature.player.shared.UiEvent
import io.github.andrianleah.xtratv.feature.player.shared.VodMessage
import io.github.andrianleah.xtratv.feature.player.shared.playPause
import io.github.andrianleah.xtratv.feature.player.shared.rememberPlaybackTime
import io.github.andrianleah.xtratv.feature.player.shared.rememberPlayerShell
import io.github.andrianleah.xtratv.feature.player.shared.speedLabel
import java.time.Instant

/**
 * A clip, full screen (mockups "Clip — playing, controls" and "Clip — ended"): OK or a D-pad key shows the channel,
 * the clip, the seek bar (as a VOD's) and the buttons ⏯ · Info; Back closes the panel, then leaves.
 */
@Composable
fun ClipScreen(onLeave: () -> Unit, onChannel: (login: String) -> Unit, viewModel: ClipViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val paused by viewModel.paused.collectAsStateWithLifecycle()
    val moving by viewModel.moving.collectAsStateWithLifecycle()
    val speed by viewModel.speed.collectAsStateWithLifecycle()
    val playing = state == ClipState.Playing
    val shell = rememberPlayerShell(onLeave, awake = state == ClipState.Opening || playing && !paused)
    var target by remember { mutableStateOf<Long?>(null) }

    LifecycleStartEffect(viewModel) {
        viewModel.resume()
        onStopOrDispose { viewModel.stop() }
    }
    val time = rememberPlaybackTime(playing && shell.ui.controlsVisible, viewModel::positionMs, viewModel::durationMs)

    PlayerRoot(shell, keysTaken = !playing, tickPaused = { paused || target != null }) {
        PlayerSurface(viewModel.mediaPlayer)
        val meta = clipMeta(playback)
        when (state) {
            ClipState.Opening -> Opening()
            ClipState.Playing -> if (shell.ui.controlsVisible) {
                ClipControls(
                    playback, viewModel.login, meta, time, target,
                    onTarget = { target = it },
                    onSeek = {
                        viewModel.seekTo(it)
                        time.positionMs = it
                    },
                    paused = paused, onPlayPause = viewModel::togglePause, speed = speed, panel = shell.ui.panel, onOpen = { shell.send(UiEvent.Open(it)) },
                    moving = moving,
                )
            }
            ClipState.Ended -> ClipEnded(playback, onReplay = viewModel::replay, onLeave = onLeave)
            ClipState.Missing -> VodMessage(DesignR.drawable.ic_clip, stringResource(R.string.clip_missing_title), stringResource(R.string.clip_missing_body), onLeave)
            ClipState.Failed -> VodMessage(DesignR.drawable.ic_info, stringResource(R.string.clip_failed_title), stringResource(R.string.player_failed_body), onLeave, viewModel::retry)
        }
        if (playing) {
            when (shell.ui.panel) {
                Panel.Speed -> SpeedPanel(speed, { viewModel.setSpeed(it); shell.send(UiEvent.Back) }, { shell.send(UiEvent.Back) }, Modifier.align(Alignment.CenterEnd))
                Panel.Info -> OnDemandInfoPanel(playback?.clip?.title, meta, viewModel.login, onChannel, Modifier.align(Alignment.CenterEnd))
                else -> Unit
            }
        }
    }
}

/** "Clip · clipped by kairo_tv · 8.1K views · 3 days ago". */
@Composable
private fun clipMeta(playback: ClipPlayback?): String {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    val clip = playback?.clip
    return listOfNotNull(
        stringResource(R.string.clip_label),
        clip?.clipper?.let { stringResource(R.string.clip_clipped_by, it) },
        clip?.let { stringResource(R.string.vod_views, formatViewers(it.views, locale)) },
        ageText(clip?.createdAt, now),
    ).joinToString(" · ")
}

@Composable
internal fun ClipControls(
    playback: ClipPlayback?,
    login: String,
    meta: String,
    time: PlaybackTime,
    target: Long?,
    onTarget: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    paused: Boolean,
    onPlayPause: () -> Unit,
    speed: Float,
    panel: Panel,
    onOpen: (Panel) -> Unit,
    /** The clip moves (it plays, and waits for no data): the bar is a wave only then. */
    moving: Boolean,
) {
    val barFocus = remember { FocusRequester() }
    val clip = playback?.clip
    Box(Modifier.fillMaxSize()) {
        BottomScrim()
        OverInfo(0, 1920, clip?.channelName ?: login, playback?.avatarUrl, brandColor(playback?.colorHex), clip?.title, meta, key = clip?.channelLogin ?: login)
        SeekRow(0, 1920, beside = false, time, target, onTarget, onSeek, onPlayPause, storyboard = null, barFocus = barFocus, playing = moving)
        Box(Modifier.absoluteOffset(y = XtraTheme.space.playerButtonsOver).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            ButtonGroup(
                listOf(
                    playPause(paused, onPlayPause),
                    GroupButton(DesignR.drawable.ic_speed, speedLabel(speed, LocalConfiguration.current.locales[0]), stringResource(R.string.player_speed)) { onOpen(Panel.Speed) },
                    GroupButton(DesignR.drawable.ic_info, null, stringResource(R.string.player_info)) { onOpen(Panel.Info) },
                ),
            )
        }
        LaunchedEffect(panel) { if (panel == Panel.None) barFocus.requestFocus() }
    }
}

/** Mockup "Clip — ended": Replay (focused) or Back. */
@Composable
internal fun ClipEnded(playback: ClipPlayback?, onReplay: () -> Unit, onLeave: () -> Unit) {
    val clip = playback?.clip
    OnDemandEnded(
        DesignR.drawable.ic_replay, stringResource(R.string.clip_ended_title),
        listOfNotNull(clip?.title, clip?.clipper?.let { stringResource(R.string.clip_clipped_by, it) }).joinToString(" · "),
        first = stringResource(R.string.clip_replay) to onReplay,
        second = stringResource(R.string.vod_back) to onLeave,
    )
}
