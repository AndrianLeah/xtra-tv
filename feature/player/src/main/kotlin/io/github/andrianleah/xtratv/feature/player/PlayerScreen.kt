package io.github.andrianleah.xtratv.feature.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import io.github.andrianleah.xtratv.core.designsystem.UnfollowDialog
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.focusTones
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.FollowPress
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.pressed
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatPanel
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.CollapsedCards
import io.github.andrianleah.xtratv.feature.player.chat.LiveCards
import io.github.andrianleah.xtratv.feature.player.chat.videoFrame
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay

internal val DPad = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)

internal val Ok = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Full-size video (Plan 2 has no chat column: mockup "Player · chat over video, solid" without its chat). OK or a
 * D-pad key shows the stream info and the controls; they hide after 5 seconds. Back closes the open panel, then leaves.
 */
@Composable
fun PlayerScreen(
    onLeave: () -> Unit,
    onChannel: (login: String) -> Unit,
    onZap: (PlayerRoute) -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ad by viewModel.adState.collectAsStateWithLifecycle()
    val qualities by viewModel.qualities.collectAsStateWithLifecycle()
    val selected by viewModel.selectedQuality.collectAsStateWithLifecycle()
    val chatLines by viewModel.chatLines.collectAsStateWithLifecycle()
    val chatPosition by viewModel.chatPosition.collectAsStateWithLifecycle()
    val chatShown by viewModel.chatShown.collectAsStateWithLifecycle()
    val chatStyle by viewModel.chatStyle.collectAsStateWithLifecycle()
    val livePosition by viewModel.position.collectAsStateWithLifecycle()
    val canRewind by viewModel.canRewind.collectAsStateWithLifecycle()
    val adSkippedBehindS by viewModel.adSkippedBehindS.collectAsStateWithLifecycle()
    val claimedPoints by viewModel.claimedPoints.collectAsStateWithLifecycle()
    val paused by viewModel.paused.collectAsStateWithLifecycle()
    val poll by viewModel.poll.collectAsStateWithLifecycle()
    val prediction by viewModel.prediction.collectAsStateWithLifecycle()
    val follow by viewModel.follow.collectAsStateWithLifecycle()
    val playing = state is PlayerState.Playing
    // The end screens have their own buttons: they keep the focus and take the remote's keys themselves.
    val ended = state is PlayerState.Offline || state == PlayerState.Failed
    val frame = videoFrame(chatPosition, chatShown && playing, chatStyle.side, chatStyle.width)
    val beside = chatShown && playing && chatPosition == ChatPosition.Beside
    var ui by remember { mutableStateOf(PlayerUi()) }
    fun send(event: UiEvent) {
        val (next, leave) = ui.on(event)
        ui = next
        if (leave) onLeave()
    }

    // The TV's screen-off timeout (5 min on the Shield) must not blank a stream nobody touches.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // Leaving the screen (sleep, Home) stops the stream; coming back reopens it at the live edge.
    var stopped by remember { mutableStateOf(false) }
    LifecycleStartEffect(viewModel) {
        // Also back from the channel's page (Info → Channel), where the follow may have changed.
        viewModel.refreshFollow()
        if (stopped) {
            stopped = false
            viewModel.open()
        }
        onStopOrDispose {
            viewModel.stop()
            stopped = true
        }
    }
    BackHandler { send(UiEvent.Back) }
    LaunchedEffect(viewModel) { viewModel.autoZap.collect { onZap(it) } }
    LaunchedEffect(ui.controlsVisible) {
        while (ui.controlsVisible) {
            delay(500)
            send(UiEvent.Tick(500))
        }
    }

    // The live bar follows the video only while the controls show, as on past broadcasts.
    var behindMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playing, ui.controlsVisible, livePosition) {
        while (playing && ui.controlsVisible) {
            behindMs = viewModel.behindMs()
            positionMs = viewModel.positionMs()
            durationMs = viewModel.durationMs()
            delay(500)
        }
    }

    val zap = ZapArrowsState(viewModel.neighbours.first, viewModel.neighbours.second) { direction -> viewModel.zap(direction)?.let(onZap) }

    val root = remember { FocusRequester() }
    val pill = remember { FocusRequester() }
    val collapsedCards = remember { CollapsedCards() }
    // No control has the focus: the screen itself does, or nothing.
    var noControlFocused by remember { mutableStateOf(true) }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                // Back first, before the focus system: left to it, the first Back only clears focus from a panel row.
                if (event.key == Key.Back) {
                    if (event.type == KeyEventType.KeyUp) send(UiEvent.Back)
                    return@onPreviewKeyEvent true
                }
                if (ended || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val hidden = !ui.controlsVisible
                when {
                    hidden && event.key in Ok -> true.also { send(UiEvent.Ok) }
                    hidden && event.key in DPad -> true.also { send(UiEvent.Key) }
                    else -> false.also { if (event.key in DPad || event.key in Ok) ui = ui.copy(idleMs = 0) }
                }
            }
            .onFocusChanged { noControlFocused = it.isFocused || !it.hasFocus }
            .focusRequester(root)
            .focusable(),
    ) {
        Box(Modifier.absoluteOffset(frame.x.px, frame.y.px).size(frame.width.px, frame.height.px)) {
            Video(viewModel)
            if (ad == AdState.Waiting && playing && beside) SkippingAd()
        }
        if (chatShown && playing) {
            // Above the controls' bottom scrim, so the chat's lower lines stay as bright as its top (frames 37, 38, 71); the panels and the cover stay above it.
            val column = Modifier.align(if (chatStyle.side == ChatSide.Left) Alignment.TopStart else Alignment.TopEnd).zIndex(CHAT_LAYER)
            val density = LocalDensity.current
            var cardsHeight by remember { mutableStateOf<Dp?>(null) }
            ChatPanel(chatLines, chatStyle, column, taken = if (poll != null || prediction != null) cardsHeight else null)
            LiveCards(
                poll, prediction, collapsedCards, buttons = ui.controlsVisible && ui.panel == Panel.None,
                onClosePoll = viewModel::closePoll, onClosePrediction = viewModel::closePrediction,
                modifier = column.width(chatStyle.width.px.px).onSizeChanged { cardsHeight = with(density) { it.height.toDp() } }
                    .padding(start = XtraTheme.space.chatX, end = XtraTheme.space.chatX, top = XtraTheme.space.liveCardTop, bottom = XtraTheme.space.liveCardGap),
            )
        }
        when (val current = state) {
            PlayerState.Opening -> Opening()
            is PlayerState.Playing -> if (ui.controlsVisible) {
                Controls(
                    current.info, viewModel.login, qualities, selected, ui.panel,
                    layout = if (beside) ControlsLayout.Beside else if (chatShown) ControlsLayout.OverWithChat else ControlsLayout.Full,
                    chatSide = chatStyle.side,
                    chatWidth = chatStyle.width.px,
                    onOpen = { send(UiEvent.Open(it)) },
                    live = LiveBarState(
                        position = livePosition, behindMs = behindMs, positionMs = positionMs, durationMs = durationMs,
                        canRewind = canRewind, playing = !paused,
                        onRewind = { viewModel.rewind(it) },
                        onSeek = { to ->
                            val delta = to - positionMs
                            if (delta < 0) viewModel.rewind(-delta) else viewModel.forward(delta)
                            positionMs = to
                        },
                        onBackToLive = { viewModel.backToLive() },
                    ),
                    zap = zap,
                    first = pill,
                    follow = follow,
                    onFollow = {
                        (follow as? FollowState.Shown)?.let {
                            when (it.pressed()) {
                                FollowPress.Follow -> viewModel.follow()
                                FollowPress.Ask -> send(UiEvent.Open(Panel.Unfollow))
                                FollowPress.Retry -> viewModel.retryFollow()
                                FollowPress.Ignore -> Unit
                            }
                        }
                    },
                )
            }
            is PlayerState.Offline -> Ended(
                stringResource(R.string.player_offline_title, current.login),
                stringResource(if (zap.previous != null || zap.next != null) R.string.player_offline_next else R.string.player_offline_body), onLeave, zap, login = current.login,
            )
            PlayerState.Failed -> Ended(stringResource(R.string.player_failed_title), stringResource(R.string.player_failed_body), onLeave, zap)
        }
        if (ad == AdState.Waiting && playing && !beside) SkippingAd(Modifier.zIndex(COVER_LAYER))
        // The chip sits at the video's top right: past the chat column when it is on the right.
        val space = XtraTheme.space
        val chat = if (chatShown && playing && chatStyle.side == ChatSide.Right) chatStyle.width.px else 0
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = if (beside) titleRowTop(chatStyle.width.px) else space.playerBadgeTop, end = chat.px + if (beside) space.playerMargin else space.page),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(space.overlayChipY),
        ) {
            AdFreeChip(ad, ui.controlsVisible, Modifier)
            AdBreakChip(adSkippedBehindS, Modifier)
        }
        // At the video's top left: the chat never covers it, nor does it cover the chat.
        PointsClaimed(claimedPoints, Modifier.absoluteOffset(frame.x.px + space.pointsLeft, maxOf(frame.y.px + space.pointsTop, space.pointsLeft)))
        if (state is PlayerState.Playing) when (ui.panel) {
            Panel.Quality -> QualityPanel(qualities, selected, viewModel.mediaPlayer, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER)) {
                viewModel.selectQuality(it)
                send(UiEvent.Back)
            }
            Panel.Info -> InfoPanel((state as PlayerState.Playing).info, onChannel, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
            Panel.Chat -> ChatOptionsPanel(viewModel.settingsStore, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
            Panel.Unfollow -> UnfollowDialog(
                (state as PlayerState.Playing).info?.displayName ?: viewModel.login,
                onConfirm = { viewModel.unfollow(); send(UiEvent.Back) },
                onCancel = { send(UiEvent.Back) },
                modifier = Modifier.align(Alignment.Center).zIndex(COVER_LAYER),
            )
            Panel.None -> Unit
        }
    }
    LaunchedEffect(ui.controlsVisible, ui.panel, ended) { if (!ui.controlsVisible && !ended) root.requestFocus() }
    // What had the focus went away (a card closed, or gone by itself): the controls take it, or the remote would be lost.
    LaunchedEffect(noControlFocused) { if (noControlFocused && ui.controlsVisible && ui.panel == Panel.None) pill.requestFocus() }
}

@OptIn(UnstableApi::class)
@Composable
private fun Video(viewModel: PlayerViewModel) {
    AndroidView(
        factory = { context -> PlayerView(context).apply { useController = false; player = viewModel.mediaPlayer } },
        modifier = Modifier.fillMaxSize(),
    )
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Opening() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(XtraTheme.size.loadingSmall))
    }
}
