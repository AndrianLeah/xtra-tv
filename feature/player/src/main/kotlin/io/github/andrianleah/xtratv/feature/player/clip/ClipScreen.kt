package io.github.andrianleah.xtratv.feature.player.clip

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.GroupButton
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.feature.player.Opening
import io.github.andrianleah.xtratv.feature.player.Panel
import io.github.andrianleah.xtratv.feature.player.PlayerRoot
import io.github.andrianleah.xtratv.feature.player.PlayerSurface
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.SpeedPanel
import io.github.andrianleah.xtratv.feature.player.UiEvent
import io.github.andrianleah.xtratv.feature.player.rememberPlaybackTime
import io.github.andrianleah.xtratv.feature.player.rememberPlayerShell
import io.github.andrianleah.xtratv.feature.player.speedLabel
import io.github.andrianleah.xtratv.feature.player.vod.BottomScrim
import io.github.andrianleah.xtratv.feature.player.vod.OnDemandInfoPanel
import io.github.andrianleah.xtratv.feature.player.vod.OverInfo
import io.github.andrianleah.xtratv.feature.player.vod.SeekRow
import io.github.andrianleah.xtratv.feature.player.vod.VodMessage
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.feature.player.ControlsToolbar
import io.github.andrianleah.xtratv.feature.player.vod.playPause

/**
 * A clip, full screen (mockups "Clip — playing, controls" and "Clip — ended"): OK or a D-pad key shows the channel,
 * the clip, the seek bar (as a VOD's) and the pill ⏯ · Info; Back closes the panel, then leaves.
 */
@Composable
fun ClipScreen(onLeave: () -> Unit, onChannel: (login: String) -> Unit, viewModel: ClipViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val paused by viewModel.paused.collectAsStateWithLifecycle()
    val speed by viewModel.speed.collectAsStateWithLifecycle()
    val playing = state == ClipState.Playing
    val shell = rememberPlayerShell(onLeave)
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
                    playback, viewModel.login, meta, time.positionMs, time.durationMs, target,
                    onTarget = { target = it },
                    onSeek = {
                        viewModel.seekTo(it)
                        time.positionMs = it
                    },
                    paused = paused, onPlayPause = viewModel::togglePause, speed = speed, panel = shell.ui.panel, onOpen = { shell.send(UiEvent.Open(it)) },
                )
            }
            ClipState.Ended -> ClipEnded(playback, onReplay = viewModel::replay, onLeave = onLeave)
            ClipState.Missing -> VodMessage(DesignR.drawable.ic_clip, stringResource(R.string.clip_missing_title), stringResource(R.string.clip_missing_body), onLeave)
            ClipState.Failed -> VodMessage(DesignR.drawable.ic_info, stringResource(R.string.clip_failed_title), stringResource(R.string.vod_failed_body), onLeave)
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
    positionMs: Long,
    durationMs: Long,
    target: Long?,
    onTarget: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    paused: Boolean,
    onPlayPause: () -> Unit,
    speed: Float,
    panel: Panel,
    onOpen: (Panel) -> Unit,
) {
    val barFocus = remember { FocusRequester() }
    val clip = playback?.clip
    Box(Modifier.fillMaxSize()) {
        BottomScrim()
        OverInfo(0, 1920, clip?.channelName ?: login, playback?.avatarUrl, brandColor(playback?.colorHex), clip?.title, meta, key = clip?.channelLogin ?: login)
        SeekRow(0, 1920, beside = false, positionMs, durationMs, target, onTarget, onSeek, onPlayPause, storyboard = null, barFocus = barFocus, playing = !paused)
        Box(Modifier.absoluteOffset(y = XtraTheme.space.playerToolbarOver).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            ControlsToolbar(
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
    val focus = remember { FocusRequester() }
    val clip = playback?.clip
    // The block sits a little above the middle, as the file draws it.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(bottom = XtraTheme.space.endedBottom), contentAlignment = Alignment.Center) {
        StateMessage(
            title = stringResource(R.string.clip_ended_title),
            body = listOfNotNull(clip?.title, clip?.clipper?.let { stringResource(R.string.clip_clipped_by, it) }).joinToString(" · "),
            content = { StateIcon(DesignR.drawable.ic_replay) },
            action = {
                Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel)) {
                    PillButton(stringResource(R.string.clip_replay), onReplay, Modifier.focusRequester(focus))
                    PillButton(stringResource(R.string.vod_back), onLeave)
                }
            },
        )
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
