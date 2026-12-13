package io.github.andrianleah.xtratv.feature.player

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.LiveBadge
import io.github.andrianleah.xtratv.core.designsystem.OverlayChip
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.SidePanel
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.focusTones
import io.github.andrianleah.xtratv.core.designsystem.formatUptime
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabels
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

private val DPad = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
private val Ok = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Full-size video (Plan 2 has no chat column: mockup "Player · chat over video, solid" without its chat). OK or a
 * D-pad key shows the stream info and the controls; they hide after 5 seconds. Back closes the open panel, then leaves.
 */
@Composable
fun PlayerScreen(onLeave: () -> Unit, viewModel: PlayerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ad by viewModel.adState.collectAsStateWithLifecycle()
    val qualities by viewModel.qualities.collectAsStateWithLifecycle()
    val selected by viewModel.selectedQuality.collectAsStateWithLifecycle()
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
    LaunchedEffect(ui.controlsVisible) {
        while (ui.controlsVisible) {
            delay(500)
            send(UiEvent.Tick(500))
        }
    }

    val root = remember { FocusRequester() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                // Back first, before the focus system: left to it, the first Back only clears focus from a panel row.
                if (event.key == Key.Back) {
                    if (event.type == KeyEventType.KeyUp) send(UiEvent.Back)
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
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
        Video(viewModel)
        when (val current = state) {
            PlayerState.Opening -> Opening()
            is PlayerState.Playing -> if (ui.controlsVisible) {
                Controls(current.info, viewModel.login, qualities, selected, ui.panel, onOpen = { send(UiEvent.Open(it)) })
            }
            is PlayerState.Offline -> Ended(stringResource(R.string.player_offline_title, current.login), stringResource(R.string.player_offline_body), onLeave)
            PlayerState.Failed -> Ended(stringResource(R.string.player_failed_title), stringResource(R.string.player_failed_body), onLeave)
        }
        if (ad == AdState.Waiting && state is PlayerState.Playing) SkippingAd()
        AdFreeChip(ad, ui.controlsVisible, Modifier.align(Alignment.TopEnd).padding(top = 72.px, end = 116.px))
        if (state is PlayerState.Playing) when (ui.panel) {
            Panel.Quality -> QualityPanel(qualities, selected, viewModel.mediaPlayer, Modifier.align(Alignment.CenterEnd)) {
                viewModel.selectQuality(it)
                send(UiEvent.Back)
            }
            Panel.Info -> InfoPanel((state as PlayerState.Playing).info, Modifier.align(Alignment.CenterEnd))
            Panel.None -> Unit
        }
    }
    LaunchedEffect(ui.controlsVisible, ui.panel) { if (!ui.controlsVisible) runCatching { root.requestFocus() } }
    LaunchedEffect(Unit) { runCatching { root.requestFocus() } }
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
private fun Opening() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = focusTones(XtraColors.TwitchPurple).shape, modifier = Modifier.size(72.px))
    }
}

/** Stream info and the controls pill, over a bottom scrim (mockup "Player · chat over video, solid"). */
@Composable
private fun Controls(info: LiveStream?, login: String, qualities: List<Quality>, selected: Quality?, panel: Panel, onOpen: (Panel) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = Instant.now() } }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(520.px)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))),
        )
        LiveBadge(Modifier.absoluteOffset(116.px, 72.px))
        val brand = brandColor(info?.colorHex)
        val shown = info ?: LiveStream(login, login, login, null, "", null, 0, null, null)
        Avatar(shown, size = 96, corner = 32f, brand = brand, modifier = Modifier.absoluteOffset(116.px, 836.px))
        Column(Modifier.absoluteOffset(236.px, 826.px).width(1100.px)) {
            Text(shown.displayName, style = XtraType.display(48), color = XtraColors.Text, maxLines = 1)
            if (shown.title.isNotEmpty()) {
                Text(shown.title, style = XtraType.body(24), color = XtraColors.Text.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val meta = listOfNotNull(
                shown.category,
                info?.let { stringResource(R.string.player_viewers, formatViewers(it.viewers, locale)) },
                formatUptime(info?.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }, now).takeIf { it.isNotEmpty() },
            ).joinToString("  ·  ")
            Text(meta, style = XtraType.body(22), color = XtraColors.Meta, maxLines = 1, modifier = Modifier.padding(top = 6.px))
        }
        val qualityLabel = selected?.let { qualityLabels(qualities)[qualities.indexOf(it).coerceAtLeast(0)] } ?: stringResource(R.string.player_quality_auto)
        val first = remember { FocusRequester() }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 1080.px - 968.px - 84.px)
                .background(XtraColors.Toolbar, CircleShape).padding(8.px),
            horizontalArrangement = Arrangement.spacedBy(6.px),
        ) {
            PillAction(DesignR.drawable.ic_quality, qualityLabel, stringResource(R.string.player_quality), Modifier.focusRequester(first)) { onOpen(Panel.Quality) }
            PillAction(DesignR.drawable.ic_info, null, stringResource(R.string.player_info)) { onOpen(Panel.Info) }
        }
        LaunchedEffect(panel) { if (panel == Panel.None) runCatching { first.requestFocus() } }
    }
}

/** A control in the pill: light when focused; [label] always shown when given, else only the icon. */
@Composable
private fun PillAction(icon: Int, label: String?, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier
            .height(68.px)
            .background(if (focused) XtraColors.Text else Color.Transparent, RoundedCornerShape(34.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (label != null) 22.px else 19.px),
        horizontalArrangement = Arrangement.spacedBy(10.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (focused) XtraColors.OnLight else XtraColors.Meta
        Icon(painterResource(icon), contentDescription = description, tint = tint, modifier = Modifier.size(30.px))
        if (label != null) Text(label, style = XtraType.label(23), color = if (focused) XtraColors.OnLight else XtraColors.Text, maxLines = 1)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun QualityPanel(qualities: List<Quality>, selected: Quality?, mediaPlayer: Any?, modifier: Modifier, onPick: (Quality?) -> Unit) {
    val labels = qualityLabels(qualities)
    val playing = (mediaPlayer as? ExoPlayer)?.videoFormat?.let { format ->
        qualities.indexOfFirst { it.height == format.height }.takeIf { it >= 0 }?.let { labels[it] }
    }
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_quality), modifier) {
        QualityRow(
            stringResource(R.string.player_quality_auto),
            playing?.let { stringResource(R.string.player_quality_now, it) },
            selected == null,
            Modifier.then(if (selected == null) Modifier.focusRequester(focus) else Modifier),
        ) { onPick(null) }
        qualities.forEachIndexed { index, quality ->
            val label = labels[index] + if (index == 0) " · " + stringResource(R.string.player_quality_source) else ""
            QualityRow(label, null, quality == selected, Modifier.then(if (quality == selected) Modifier.focusRequester(focus) else Modifier)) { onPick(quality) }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun QualityRow(label: String, detail: String?, checked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier
            .fillMaxWidth()
            .background(if (focused) XtraColors.Text else Color.Transparent, RoundedCornerShape(24.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 24.px, vertical = 14.px),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = XtraType.body(28), color = if (focused) XtraColors.OnLight else XtraColors.Text, maxLines = 1)
            if (detail != null) Text(detail, style = XtraType.body(22), color = if (focused) XtraColors.OnLight else XtraColors.Secondary, maxLines = 1)
        }
        if (checked) Icon(painterResource(DesignR.drawable.ic_check), contentDescription = null, tint = if (focused) XtraColors.OnLight else XtraColors.Text, modifier = Modifier.size(30.px))
    }
}

@Composable
private fun InfoPanel(info: LiveStream?, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val started = info?.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }
    val focus = remember { FocusRequester() }
    SidePanel(stringResource(R.string.player_info), modifier.focusRequester(focus).focusable()) {
        if (info == null) return@SidePanel
        Text(info.title, style = XtraType.body(26), color = XtraColors.Text)
        info.category?.let { Text(it, style = XtraType.body(24), color = XtraColors.Secondary) }
        Text(stringResource(R.string.player_viewers, formatViewers(info.viewers, locale)), style = XtraType.body(24), color = XtraColors.Secondary)
        if (started != null) {
            Text(
                stringResource(R.string.player_live_for, formatUptime(started, Instant.ofEpochMilli(now)), DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(started)),
                style = XtraType.body(24),
                color = XtraColors.Secondary,
            )
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** The ad is withheld: an opaque cover until a clean copy plays (mockup "Player · skipping an ad"). Never an ad frame. */
@Composable
private fun SkippingAd() {
    val purple = focusTones(XtraColors.TwitchPurple)
    Column(
        Modifier.fillMaxSize().background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.px, Alignment.CenterVertically),
    ) {
        Icon(painterResource(DesignR.drawable.ic_logo), contentDescription = null, tint = purple.shape, modifier = Modifier.size(72.px))
        Text(stringResource(R.string.player_skipping_title), style = XtraType.display(48), color = XtraColors.Text)
        Text(stringResource(R.string.player_skipping_body), style = XtraType.body(26), color = XtraColors.Secondary, textAlign = TextAlign.Center)
    }
}

/** "Ad skipped · ad-free copy, 720p60": with the controls, and for 5 seconds after the source changes. */
@Composable
private fun AdFreeChip(ad: AdState, controlsVisible: Boolean, modifier: Modifier) {
    val alternate = ad as? AdState.AlternateSource
    var recent by remember { mutableStateOf(false) }
    LaunchedEffect(alternate?.playerType, alternate?.height) {
        recent = alternate != null
        delay(5_000)
        recent = false
    }
    if (alternate == null || !(controlsVisible || recent)) return
    val quality = alternate.height?.let { h -> "${h}p" + (alternate.frameRate?.takeIf { it >= 50f }?.let { "%.0f".format(it) } ?: "") }
    OverlayChip(
        if (quality != null) stringResource(R.string.player_ad_free, quality) else stringResource(R.string.player_ad_free_plain),
        modifier,
        dotColor = XtraColors.AdFreeDot,
    )
}

/** The stream is offline, or could not be opened (mockup "Player · stream ended"). */
@Composable
private fun Ended(title: String, body: String, onLeave: () -> Unit) {
    val focus = remember { FocusRequester() }
    Column(
        Modifier.fillMaxSize().background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.px, Alignment.CenterVertically),
    ) {
        Text(title, style = XtraType.display(48), color = XtraColors.Text)
        Text(body, style = XtraType.body(26), color = XtraColors.Secondary)
        PillButton(stringResource(R.string.player_back_to_following), onLeave, Modifier.focusRequester(focus))
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
