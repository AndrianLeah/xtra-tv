package io.github.andrianleah.xtratv.feature.player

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.UnfollowDialog
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.focusTones
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.press
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatPanel
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.CollapsedCards
import io.github.andrianleah.xtratv.feature.player.chat.LiveCards
import io.github.andrianleah.xtratv.feature.player.chat.videoFrame
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay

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
    val raid by viewModel.raid.collectAsStateWithLifecycle()
    val raided by viewModel.raided.collectAsStateWithLifecycle()
    val playing = state is PlayerState.Playing
    // The end screens have their own buttons: they keep the focus and take the remote's keys themselves.
    val ended = state is PlayerState.Offline || state == PlayerState.Failed
    val frame = videoFrame(chatPosition, chatShown && playing, chatStyle.side, chatStyle.width)
    val beside = chatShown && playing && chatPosition == ChatPosition.Beside
    val shell = rememberPlayerShell(onLeave)

    // Leaving the screen (sleep, Home) stops the stream; coming back reopens it at the live edge.
    // The view model knows it was stopped: the composition may be gone and back (Info → Channel → Back).
    LifecycleStartEffect(viewModel) {
        // Also back from the channel's page, where the follow may have changed.
        viewModel.refreshFollow()
        viewModel.resume()
        onStopOrDispose { viewModel.stop() }
    }
    LaunchedEffect(viewModel) { viewModel.autoZap.collect { onZap(it) } }

    // The live bar follows the video only while the controls show, as on past broadcasts; it also reads how far behind
    // live the video is, so it keeps its own poll instead of PlaybackTime.
    var behindMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playing, shell.ui.controlsVisible, livePosition) {
        while (playing && shell.ui.controlsVisible) {
            behindMs = viewModel.behindMs()
            positionMs = viewModel.positionMs()
            durationMs = viewModel.durationMs()
            delay(PLAYER_TICK_MS)
        }
    }

    val zap = ZapArrowsState(viewModel.neighbours.first, viewModel.neighbours.second) { direction -> viewModel.zap(direction)?.let(onZap) }

    val pill = remember { FocusRequester() }
    val stay = remember { FocusRequester() }
    val collapsedCards = remember { CollapsedCards() }
    // No control has the focus: the screen itself does, or nothing.
    var noControlFocused by remember { mutableStateOf(true) }
    // "Skipping an ad": beside the chat it takes the video's place; otherwise it covers the whole screen, the raid card too.
    val skipping = ad == AdState.Waiting && playing
    val covered = skipping && !beside
    // The raid card shows over a stream that plays; while it does, uncovered, and no panel is open, Back and OK on hidden
    // controls stay here.
    val raidCard = raid.takeIf { playing }
    PlayerRoot(
        shell, keysTaken = ended, tickPaused = { false },
        modifier = Modifier.onFocusChanged { noControlFocused = it.isFocused || !it.hasFocus },
        answer = if (raidCard != null && !covered && shell.ui.panel == Panel.None) viewModel::stayHere else null,
    ) {
        Box(Modifier.absoluteOffset(frame.x.px, frame.y.px).size(frame.width.px, frame.height.px)) {
            PlayerSurface(viewModel.mediaPlayer)
            if (skipping && beside) SkippingAd()
        }
        // Above the controls' bottom scrim, so the chat's lower lines stay as bright as its top (frames 37, 38, 71); the panels and the cover stay above it.
        val column = Modifier.align(if (chatStyle.side == ChatSide.Left) Alignment.TopStart else Alignment.TopEnd).zIndex(CHAT_LAYER)
        val buttons = shell.ui.controlsVisible && shell.ui.panel == Panel.None
        if (chatShown && playing) {
            val density = LocalDensity.current
            var cardsHeight by remember { mutableStateOf<Dp?>(null) }
            ChatPanel(chatLines, chatStyle, column, taken = if (raidCard != null || poll != null || prediction != null) cardsHeight else null)
            LiveCards(
                raidCard, poll, prediction, collapsedCards, buttons, raidFocused = !shell.ui.controlsVisible, stayFocus = stay, onStay = viewModel::stayHere,
                onClosePoll = viewModel::closePoll, onClosePrediction = viewModel::closePrediction,
                modifier = column.width(chatStyle.width.px.px).onSizeChanged { cardsHeight = with(density) { it.height.toDp() } }
                    .padding(start = XtraTheme.space.chatX, end = XtraTheme.space.chatX, top = XtraTheme.space.liveCardTop, bottom = XtraTheme.space.liveCardGap),
            )
        } else if (raidCard != null) {
            // The chat hidden: the same card, as wide, in the same corner over the video.
            val margin = XtraTheme.space.playerMargin
            LiveCards(
                raidCard, null, null, collapsedCards, buttons, raidFocused = !shell.ui.controlsVisible, stayFocus = stay, onStay = viewModel::stayHere,
                onClosePoll = {}, onClosePrediction = {},
                modifier = column.padding(start = margin, top = margin, end = margin).width(chatStyle.width.px.px - XtraTheme.space.chatX * 2),
            )
        }
        when (val current = state) {
            PlayerState.Opening -> Opening()
            is PlayerState.Playing -> if (shell.ui.controlsVisible) {
                Controls(
                    current.info, viewModel.login, qualities, selected, shell.ui.panel,
                    layout = if (beside) ControlsLayout.Beside else if (chatShown) ControlsLayout.OverWithChat else ControlsLayout.Full,
                    chatSide = chatStyle.side,
                    chatWidth = chatStyle.width.px,
                    onOpen = { shell.send(UiEvent.Open(it)) },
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
                        (follow as? FollowState.Shown)?.press(viewModel::follow, onAsk = { shell.send(UiEvent.Open(Panel.Unfollow)) }, onRetry = viewModel::retryFollow)
                    },
                )
            }
            is PlayerState.Offline -> Ended(
                stringResource(R.string.player_offline_title, current.login),
                stringResource(if (zap.previous != null || zap.next != null) R.string.player_offline_next else R.string.player_offline_body), onLeave, zap, login = current.login,
                raided = raided, onRaided = { viewModel.openRaided()?.let(onZap) },
            )
            PlayerState.Failed -> Ended(stringResource(R.string.player_failed_title), stringResource(R.string.player_failed_body), onLeave, zap)
        }
        if (covered) SkippingAd(Modifier.zIndex(COVER_LAYER))
        // The chip sits at the video's top right: past the chat column when it is on the right.
        val space = XtraTheme.space
        val chat = if (chatShown && playing && chatStyle.side == ChatSide.Right) chatStyle.width.px else 0
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = if (beside) titleRowTop(chatStyle.width.px) else space.playerBadgeTop, end = chat.px + if (beside) space.playerMargin else space.page),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(space.overlayChipY),
        ) {
            AdFreeChip(ad, shell.ui.controlsVisible, Modifier)
            AdBreakChip(adSkippedBehindS, Modifier)
        }
        // At the video's top left: the chat never covers it, nor does it cover the chat.
        PointsClaimed(claimedPoints, Modifier.absoluteOffset(frame.x.px + space.pointsLeft, maxOf(frame.y.px + space.pointsTop, space.pointsLeft)))
        if (state is PlayerState.Playing) when (shell.ui.panel) {
            Panel.Quality -> QualityPanel(qualities, selected, viewModel.mediaPlayer, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER)) {
                viewModel.selectQuality(it)
                shell.send(UiEvent.Back)
            }
            Panel.Info -> InfoPanel((state as PlayerState.Playing).info, onChannel, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
            Panel.Chat -> ChatOptionsPanel(viewModel.settingsStore, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER))
            Panel.Unfollow -> UnfollowDialog(
                (state as PlayerState.Playing).info?.displayName ?: viewModel.login,
                onConfirm = { viewModel.unfollow(); shell.send(UiEvent.Back) },
                onCancel = { shell.send(UiEvent.Back) },
                modifier = Modifier.align(Alignment.Center).zIndex(COVER_LAYER),
            )
            Panel.None, Panel.Speed, Panel.Chapters -> Unit
        }
    }
    // What had the focus went away (a card closed, or gone by itself): the raid card's Stay here takes it while the card
    // shows, else the controls, or the remote would be lost.
    LaunchedEffect(noControlFocused) {
        if (noControlFocused && shell.ui.controlsVisible && shell.ui.panel == Panel.None) (if (raidCard != null) stay else pill).requestFocus()
    }
    // The raid card takes the focus once when it comes, and once when a panel over it closes; with the controls hidden OK
    // already answers it. Not at each second of its countdown, nor when it goes now: the same raid. When a panel closes
    // the controls give the pill the focus first (PlayerControls); this effect comes after theirs in the composition, so
    // it starts after it and Stay here keeps the focus.
    LaunchedEffect(raidCard?.raid?.id, shell.ui.panel) {
        if (raidCard != null && shell.ui.panel == Panel.None && shell.ui.controlsVisible) stay.requestFocus()
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Opening() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(XtraTheme.size.loadingSmall))
    }
}
