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
import androidx.compose.ui.platform.testTag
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
import io.github.andrianleah.xtratv.feature.player.chat.clearOfChat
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
    val moving by viewModel.moving.collectAsStateWithLifecycle()
    val paused by viewModel.paused.collectAsStateWithLifecycle()
    val playingQuality by viewModel.playingQuality.collectAsStateWithLifecycle()
    val backToLiveFailed by viewModel.backToLiveFailed.collectAsStateWithLifecycle()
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
    // What the chat leaves of the video: the points and the chips keep to it.
    val clear = clearOfChat(beside, chatShown && playing, chatStyle.side, chatStyle.width.px)
    val shell = rememberPlayerShell(onLeave, awake = !ended && !paused)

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
        Box(Modifier.absoluteOffset(frame.x.px, frame.y.px).size(frame.width.px, frame.height.px).testTag("player-video")) {
            PlayerSurface(viewModel.mediaPlayer)
            if (skipping && beside) SkippingAd()
        }
        // Above the controls' bottom scrim, so the chat's lower lines stay as bright as its top (frames 37, 38, 71); the panels and the cover stay above it.
        val column = Modifier.align(if (chatStyle.side == ChatSide.Left) Alignment.TopStart else Alignment.TopEnd).zIndex(CHAT_LAYER)
        // Under the cover nothing of the cards can be reached: nothing unseen is pressed.
        val buttons = shell.ui.controlsVisible && shell.ui.panel == Panel.None && !covered
        val withChat = chatShown && playing
        val density = LocalDensity.current
        var cardsHeight by remember { mutableStateOf<Dp?>(null) }
        if (withChat) ChatPanel(chatLines, chatStyle, column, taken = if (raidCard != null || poll != null || prediction != null) cardsHeight else null)
        LiveCards(
            raidCard, poll.takeIf { withChat }, prediction.takeIf { withChat }, collapsedCards, buttons, raidFocused = !shell.ui.controlsVisible,
            stayFocus = stay, onStay = viewModel::stayHere, onClosePoll = viewModel::closePoll, onClosePrediction = viewModel::closePrediction,
            modifier = if (withChat) {
                column.width(chatStyle.width.px.px).onSizeChanged { cardsHeight = with(density) { it.height.toDp() } }
                    .padding(start = XtraTheme.space.chatX, end = XtraTheme.space.chatX, top = XtraTheme.space.liveCardTop, bottom = XtraTheme.space.liveCardGap)
            } else {
                // The chat hidden: the raid card alone, as wide, in the same corner over the video.
                val margin = XtraTheme.space.playerMargin
                column.padding(start = margin, top = margin, end = margin).width(chatStyle.width.px.px - XtraTheme.space.chatX * 2)
            },
        )
        // The cover first: the controls, raised to its layer while it shows, and the panels are drawn over it.
        if (covered) SkippingAd(Modifier.zIndex(COVER_LAYER))
        when (val current = state) {
            PlayerState.Opening -> Opening()
            is PlayerState.Playing -> if (shell.ui.controlsVisible) {
                Box(Modifier.fillMaxSize().zIndex(if (covered) COVER_LAYER else 0f).testTag("controls-layer")) {
                    Controls(
                        current.info, viewModel.login, qualities, selected, shell.ui.panel,
                        layout = if (beside) ControlsLayout.Beside else if (chatShown) ControlsLayout.OverWithChat else ControlsLayout.Full,
                        chatSide = chatStyle.side,
                        chatWidth = chatStyle.width.px,
                        onOpen = { shell.send(UiEvent.Open(it)) },
                        live = LiveBarState(
                            position = livePosition, behindMs = behindMs, positionMs = positionMs, durationMs = durationMs,
                            canRewind = canRewind, playing = moving,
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
            }
            is PlayerState.Offline -> Ended(
                stringResource(R.string.player_offline_title, current.login),
                stringResource(if (zap.previous != null || zap.next != null) R.string.player_offline_next else R.string.player_offline_body), onLeave, zap, login = current.login,
                raided = raided, onRaided = { viewModel.openRaided()?.let(onZap) },
            )
            PlayerState.Failed -> Ended(stringResource(R.string.player_failed_title), stringResource(R.string.player_failed_body), onLeave, zap, onRetry = viewModel::retry)
        }
        // The chips sit at the video's top right: past the chat column when it is on the right.
        val space = XtraTheme.space
        val chatOnTheRight = clear.chatOnTheRight
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = if (beside) space.playerTitleTop else space.playerBadgeTop, end = chatOnTheRight.px + if (beside) space.playerMargin else space.page),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(space.overlayChipY),
        ) {
            if (playing) AdFreeChip(ad, shell.ui.controlsVisible, Modifier)
            AdBreakChip(adSkippedBehindS, Modifier)
            BackToLiveFailedChip(backToLiveFailed && playing, Modifier)
        }
        // At the top left of what the chat leaves of the video: the chat never covers it, nor does it cover the chat.
        PointsClaimed(claimedPoints, Modifier.absoluteOffset(clear.x.px + space.pointsLeft, maxOf(clear.y.px + space.pointsTop, space.pointsLeft)))
        if (state is PlayerState.Playing) when (shell.ui.panel) {
            Panel.Quality -> QualityPanel(qualities, selected, playingQuality, Modifier.align(Alignment.CenterEnd).zIndex(COVER_LAYER)) {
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
        if (noControlFocused && shell.ui.controlsVisible && shell.ui.panel == Panel.None) (if (raidCard != null && !covered) stay else pill).requestFocus()
    }
    // The raid card takes the focus once when it comes, once when a panel over it closes, and once when the ad cover over it
    // lifts; with the controls hidden OK
    // already answers it. Not at each second of its countdown, nor when it goes now: the same raid. When a panel closes
    // the controls give the buttons the focus first (PlayerControls); this effect comes after theirs in the composition, so
    // it starts after it and Stay here keeps the focus.
    LaunchedEffect(raidCard?.raid?.id, shell.ui.panel, covered) {
        if (raidCard != null && shell.ui.panel == Panel.None && shell.ui.controlsVisible && !covered) stay.requestFocus()
    }
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Opening() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(XtraTheme.size.loadingSmall))
    }
}
