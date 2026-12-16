package io.github.andrianleah.xtratv.feature.player.vod

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import io.github.andrianleah.xtratv.feature.player.CHAT_LAYER
import io.github.andrianleah.xtratv.feature.player.COVER_LAYER
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.feature.player.ChatOptionsPanel
import io.github.andrianleah.xtratv.feature.player.DPad
import io.github.andrianleah.xtratv.feature.player.Ok
import io.github.andrianleah.xtratv.feature.player.Opening
import io.github.andrianleah.xtratv.feature.player.Panel
import io.github.andrianleah.xtratv.feature.player.PlayerUi
import io.github.andrianleah.xtratv.feature.player.QualityPanel
import io.github.andrianleah.xtratv.feature.player.R
import io.github.andrianleah.xtratv.feature.player.UiEvent
import io.github.andrianleah.xtratv.feature.player.chat.ChatPanel
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.videoFrame
import kotlinx.coroutines.delay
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
    val paused by viewModel.paused.collectAsStateWithLifecycle()
    val chatLines by viewModel.chatLines.collectAsStateWithLifecycle()
    val chatPosition by viewModel.chatPosition.collectAsStateWithLifecycle()
    val chatShown by viewModel.chatShown.collectAsStateWithLifecycle()
    val chatStyle by viewModel.chatStyle.collectAsStateWithLifecycle()
    val playing = state == VodState.Playing
    val frame = videoFrame(chatPosition, chatShown && playing, chatStyle.side, chatStyle.width)
    val beside = chatShown && playing && chatPosition == ChatPosition.Beside
    var ui by remember { mutableStateOf(PlayerUi()) }
    val now = remember { java.time.Instant.now() }
    var target by remember { mutableStateOf<Long?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    fun send(event: UiEvent) {
        val (next, leave) = ui.on(event)
        ui = next
        if (leave) onLeave()
    }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // Leaving the screen (Home, sleep, another screen) saves the position and stops; coming back goes on from there.
    var stopped by remember { mutableStateOf(false) }
    LifecycleStartEffect(viewModel) {
        if (stopped) {
            stopped = false
            viewModel.reopen()
        }
        onStopOrDispose {
            viewModel.stop()
            stopped = true
        }
    }
    BackHandler { send(UiEvent.Back) }
    LaunchedEffect(ui.controlsVisible) {
        while (ui.controlsVisible) {
            delay(500)
            if (!paused && target == null) send(UiEvent.Tick(500))
        }
    }
    // The time and the bar follow the video only while the controls show.
    LaunchedEffect(playing, ui.controlsVisible) {
        while (playing && ui.controlsVisible) {
            position = viewModel.positionMs()
            duration = viewModel.durationMs()
            delay(500)
        }
    }

    val root = remember { FocusRequester() }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Back) {
                    if (event.type == KeyEventType.KeyUp) send(UiEvent.Back)
                    return@onPreviewKeyEvent true
                }
                // The prompt and the end screens take their keys themselves.
                if (!playing || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val hidden = !ui.controlsVisible
                when {
                    hidden && event.key in Ok -> true.also { send(UiEvent.Ok) }
                    hidden && event.key in DPad -> true.also { send(UiEvent.Key) }
                    else -> false.also { if (event.key in DPad || event.key in Ok) ui = ui.copy(idleMs = 0) }
                }
            }
            .focusRequester(root)
            .focusable(),
    ) {
        Box(Modifier.absoluteOffset(frame.x.px, frame.y.px).size(frame.width.px, frame.height.px)) { VideoSurface(viewModel.mediaPlayer) }
        // Above the controls' bottom scrim; the panels stay above the chat.
        if (chatShown && playing) ChatPanel(chatLines, chatStyle, Modifier.align(if (chatStyle.side == ChatSide.Left) Alignment.TopStart else Alignment.TopEnd).zIndex(CHAT_LAYER))
        when (val current = state) {
            VodState.Opening -> Opening()
            is VodState.Resume -> ResumePrompt(current.savedMs, details, viewModel::resume, viewModel::startOver)
            VodState.Playing -> if (ui.controlsVisible) {
                VodControls(
                    details = details, login = viewModel.login, beside = beside, frame = frame,
                    chatShown = chatShown, chatSide = chatStyle.side, chatWidth = chatStyle.width.px,
                    positionMs = position, durationMs = duration, target = target,
                    onTarget = { target = it },
                    onSeek = {
                        viewModel.seekTo(it)
                        position = it
                    },
                    paused = paused, onPlayPause = viewModel::togglePause,
                    storyboard = storyboard, qualities = qualities, selected = selected, panel = ui.panel,
                    onOpen = { send(UiEvent.Open(it)) },
                )
            }
            VodState.Ended -> VodEnded(details, viewModel.login, onLeave, viewModel::replay)
            VodState.SubscribersOnly -> VodMessage(
                DesignR.drawable.ic_info,
                stringResource(R.string.vod_subs_title),
                stringResource(R.string.vod_subs_body, details?.video?.channelName ?: viewModel.login),
                onLeave,
            )
            VodState.Failed -> VodMessage(DesignR.drawable.ic_info, stringResource(R.string.vod_failed_title), stringResource(R.string.vod_failed_body), onLeave)
        }
        if (playing) {
            when (ui.panel) {
                Panel.Quality -> QualityPanel(qualities, selected, viewModel.mediaPlayer, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER)) {
                    viewModel.selectQuality(it)
                    send(UiEvent.Back)
                }
                Panel.Info -> OnDemandInfoPanel(details?.video?.title, vodMeta(details, now), viewModel.login, onChannel, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
                Panel.Chat -> ChatOptionsPanel(viewModel.settingsStore, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
                Panel.None -> Unit
            }
        }
    }
    // Hidden controls hand focus back to the screen, for OK and the D-pad; not once the video has stopped playing,
    // where the prompt or the end screen holds it.
    LaunchedEffect(ui.controlsVisible, ui.panel) { if (!ui.controlsVisible && playing) runCatching { root.requestFocus() } }
    LaunchedEffect(Unit) { runCatching { root.requestFocus() } }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(player: Player?) {
    AndroidView(
        factory = { context -> PlayerView(context).apply { useController = false; this.player = player } },
        modifier = Modifier.fillMaxSize(),
    )
}
