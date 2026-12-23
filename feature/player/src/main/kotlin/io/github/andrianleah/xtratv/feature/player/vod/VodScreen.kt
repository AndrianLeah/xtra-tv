package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.chat.ChatPanel
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.clearOfChat
import io.github.andrianleah.xtratv.feature.player.chat.videoFrame
import io.github.andrianleah.xtratv.feature.player.shared.CHAT_LAYER
import io.github.andrianleah.xtratv.feature.player.shared.COVER_LAYER
import io.github.andrianleah.xtratv.feature.player.shared.ChaptersPanel
import io.github.andrianleah.xtratv.feature.player.shared.ChatOptionsPanel
import io.github.andrianleah.xtratv.feature.player.shared.OnDemandInfoPanel
import io.github.andrianleah.xtratv.feature.player.shared.Opening
import io.github.andrianleah.xtratv.feature.player.shared.Panel
import io.github.andrianleah.xtratv.feature.player.shared.PlayerRoot
import io.github.andrianleah.xtratv.feature.player.shared.PlayerSurface
import io.github.andrianleah.xtratv.feature.player.shared.QualityPanel
import io.github.andrianleah.xtratv.feature.player.shared.SpeedPanel
import io.github.andrianleah.xtratv.feature.player.shared.UiEvent
import io.github.andrianleah.xtratv.feature.player.shared.VodMessage
import io.github.andrianleah.xtratv.feature.player.shared.rememberPlaybackTime
import io.github.andrianleah.xtratv.feature.player.shared.rememberPlayerShell
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * A past broadcast, its chat replayed beside it by default (the live chat options apply). OK or a D-pad key shows the
 * controls with the seek bar focused; they stay while paused or seeking, and hide after 5 seconds otherwise. Back
 * closes the open panel, then leaves; leaving saves where the video was.
 */
@Composable
fun VodScreen(onLeave: () -> Unit, onChannel: (login: String) -> Unit, viewModel: VodViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val details by viewModel.details.collectAsStateWithLifecycle()
    val storyboard by viewModel.storyboard.collectAsStateWithLifecycle()
    val qualities by viewModel.qualities.collectAsStateWithLifecycle()
    val selected by viewModel.selectedQuality.collectAsStateWithLifecycle()
    val playingQuality by viewModel.playingQuality.collectAsStateWithLifecycle()
    val paused by viewModel.paused.collectAsStateWithLifecycle()
    val moving by viewModel.moving.collectAsStateWithLifecycle()
    val speed by viewModel.speed.collectAsStateWithLifecycle()
    val chapters by viewModel.chapters.collectAsStateWithLifecycle()
    val chatLines = viewModel.chatLines.collectAsStateWithLifecycle()
    val chatShown by viewModel.chatShown.collectAsStateWithLifecycle()
    val chatStyle by viewModel.chatStyle.collectAsStateWithLifecycle()
    val playing = state == VodState.Playing
    val frame = videoFrame(chatStyle.position, chatShown && playing, chatStyle.side, chatStyle.width)
    val beside = chatShown && playing && chatStyle.position == ChatPosition.Beside
    val shell = rememberPlayerShell(onLeave)
    val now = remember { java.time.Instant.now() }
    var target by remember { mutableStateOf<Long?>(null) }

    // Leaving the screen (Home, sleep, another screen) saves the position and stops; coming back goes on from there.
    LifecycleStartEffect(viewModel) {
        viewModel.resumeAfterStop()
        onStopOrDispose { viewModel.stop() }
    }
    // The time and the bar follow the video only while the controls show.
    val time = rememberPlaybackTime(playing && shell.ui.controlsVisible, viewModel::positionMs, viewModel::durationMs)

    // The prompt and the end screens take their keys themselves.
    PlayerRoot(shell, awake = state == VodState.Opening || playing && !paused, keysTaken = !playing, tickPaused = { paused || target != null }) {
        Box(Modifier.absoluteOffset(frame.x.px, frame.y.px).size(frame.width.px, frame.height.px).testTag("player-video")) { PlayerSurface(viewModel.mediaPlayer) }
        // Above the controls' bottom scrim; the panels stay above the chat.
        if (chatShown && playing) ChatPanel({ chatLines.value }, chatStyle, Modifier.align(if (chatStyle.side == ChatSide.Left) Alignment.TopStart else Alignment.TopEnd).zIndex(CHAT_LAYER))
        when (val current = state) {
            VodState.Opening -> Opening()
            is VodState.Resume -> ResumePrompt(current.savedMs, details, viewModel::resume, viewModel::startOver)
            VodState.Playing -> if (shell.ui.controlsVisible) {
                VodControls(
                    details = details, login = viewModel.login, beside = beside,
                    clear = clearOfChat(beside, chatShown && playing, chatStyle.side, chatStyle.width.px),
                    time = time, target = target,
                    onTarget = { target = it },
                    onSeek = {
                        viewModel.seekTo(it)
                        time.positionMs = it
                    },
                    paused = paused, onPlayPause = viewModel::togglePause,
                    storyboard = storyboard, qualities = qualities, selected = selected, speed = speed, panel = shell.ui.panel,
                    onOpen = { shell.send(UiEvent.Open(it)) }, hasChapters = chapters.isNotEmpty(), moving = moving,
                )
            }
            VodState.Ended -> VodEnded(details, viewModel.login, onLeave, viewModel::replay)
            VodState.SubscribersOnly -> VodMessage(
                DesignR.drawable.ic_info,
                stringResource(R.string.vod_subs_title),
                stringResource(R.string.vod_subs_body, details?.video?.channelName ?: viewModel.login),
                onLeave,
            )
            VodState.Failed -> VodMessage(DesignR.drawable.ic_info, stringResource(R.string.vod_failed_title), stringResource(R.string.player_failed_body), onLeave, viewModel::retry)
        }
        if (playing) {
            when (shell.ui.panel) {
                Panel.Quality -> QualityPanel(qualities, selected, playingQuality, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER)) {
                    viewModel.selectQuality(it)
                    shell.send(UiEvent.Back)
                }
                Panel.Speed -> SpeedPanel(speed, { viewModel.setSpeed(it); shell.send(UiEvent.Back) }, { shell.send(UiEvent.Back) }, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
                Panel.Chapters -> ChaptersPanel(
                    chapters, chapterPlaying(chapters, viewModel.positionMs()),
                    { viewModel.seekToChapter(it); shell.send(UiEvent.Back) }, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER),
                )
                Panel.Info -> OnDemandInfoPanel(details?.video?.title, vodMeta(details, now, withKind = true), viewModel.login, onChannel, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
                Panel.Chat -> ChatOptionsPanel(viewModel.settingsStore, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
                Panel.None, Panel.Unfollow -> Unit
            }
        }
    }
}
