package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.LiveBadge
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatUptime
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabels
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import java.time.Instant
import kotlinx.coroutines.delay

// The stream info and the controls pill, laid out for each chat position.
/** Stream info and the controls pill, over a bottom scrim (mockup "Player · chat over video, solid"). */
/** Where the stream info and the pill go: in the black bars beside the chat, or over the video. */
internal enum class ControlsLayout { Beside, OverWithChat, Full }

@Composable
internal fun Controls(
    info: LiveStream?,
    login: String,
    qualities: List<Quality>,
    selected: Quality?,
    panel: Panel,
    layout: ControlsLayout,
    chatSide: ChatSide,
    chatWidth: Int,
    onOpen: (Panel) -> Unit,
    live: LiveBarState = LiveBarState(),
    zap: ZapArrowsState = ZapArrowsState(),
    /** The pill's first action, where the focus starts. */
    first: FocusRequester = remember { FocusRequester() },
) {
    // With the chat on the left, everything placed from the left edge moves past the column.
    val start = if (layout != ControlsLayout.Full && chatSide == ChatSide.Left) chatWidth else 0
    // Where the video's area ends on the right: before the chat column when it lies over the video's right side.
    val right = 1920 - if (layout == ControlsLayout.OverWithChat && chatSide == ChatSide.Right) chatWidth else 0
    // The pill ends 51 px before the column (chat on the right) or the screen edge (chat on the left).
    val pillEnd = (if (chatSide == ChatSide.Right) chatWidth else 0) + 51
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = Instant.now() } }
    val startedAt = info?.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
    val brand = brandColor(info?.colorHex)
    val shown = info ?: LiveStream(login, login, login, null, "", null, 0, null, null)
    val meta = listOfNotNull(
        shown.category,
        info?.let { stringResource(R.string.player_viewers, formatViewers(it.viewers, locale)) },
        formatUptime(startedAt, now).takeIf { it.isNotEmpty() },
    ).joinToString("  ·  ")
    Box(Modifier.fillMaxSize()) {
        if (layout == ControlsLayout.Beside) {
            // Mockup "Player · chat beside video": info in the black bars above and below the video.
            Row(Modifier.absoluteOffset((start + 56).px, 44.px).width((1920 - chatWidth - 116).px), verticalAlignment = Alignment.CenterVertically) {
                // The mockup's slot for "LIVE"; a longer mark ("В ЭФИРЕ") moves the title.
                Box(Modifier.widthIn(min = 94.px).padding(end = 16.px)) { LiveBadge() }
                if (shown.title.isNotEmpty()) {
                    Text(shown.title, style = XtraType.body(24), color = XtraColors.Meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Avatar(shown, size = 68, corner = 24f, brand = brand, modifier = Modifier.absoluteOffset((start + 56).px, 994.px))
            Column(Modifier.absoluteOffset((start + 144).px, 986.px).width(760.px)) {
                Text(shown.displayName, style = XtraType.display(34), color = XtraColors.Text, maxLines = 1)
                Text(meta, style = XtraType.body(20), color = XtraColors.Meta, maxLines = 1)
            }
        } else {
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().height(640.px)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))),
            )
            LiveBadge(Modifier.absoluteOffset((start + 116).px, 72.px))
            Avatar(shown, size = 96, corner = 32f, brand = brand, modifier = Modifier.absoluteOffset((start + 116).px, 690.px))
            Column(Modifier.absoluteOffset((start + 236).px, 680.px).width(if (layout == ControlsLayout.Full) 1100.px else 680.px)) {
                Text(shown.displayName, style = XtraType.display(48), color = XtraColors.Text, maxLines = 1)
                if (shown.title.isNotEmpty()) {
                    Text(shown.title, style = XtraType.body(24), color = XtraColors.Text.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(meta, style = XtraType.body(22), color = XtraColors.Meta, maxLines = 1, modifier = Modifier.padding(top = 6.px))
            }
        }
        // Mockups "Player — live bar: …": the bar row above the pill, as on past broadcasts.
        val beside = layout == ControlsLayout.Beside
        val barFocus = remember { FocusRequester() }
        val barLeft = start + if (beside) 56 else 116
        val barRight = (if (beside) start + 1920 - chatWidth else right) - if (beside) 56 else 116
        // The arrows stand at the same margins as the bar.
        ZapArrows(zap, left = barLeft, right = barRight)
        LiveBar(
            position = live.position, behindMs = live.behindMs, positionMs = live.positionMs, durationMs = live.durationMs,
            uptimeMs = startedAt?.let { java.time.Duration.between(it, now).toMillis().coerceAtLeast(0) },
            canRewind = live.canRewind, onRewind = live.onRewind, onSeek = live.onSeek, onBackToLive = live.onBackToLive,
            barFocus = barFocus, beside = beside,
            modifier = Modifier.absoluteOffset(barLeft.px, (if (beside) 932 else 865).px).size((barRight - barLeft).px, 48.px),
        )
        val qualityLabel = selected?.let { qualityLabels(qualities)[qualities.indexOf(it).coerceAtLeast(0)] } ?: stringResource(R.string.player_quality_auto)
        val pill: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier.background(XtraColors.Toolbar, CircleShape).padding(8.px), horizontalArrangement = Arrangement.spacedBy(6.px)) {
                PillAction(DesignR.drawable.ic_chat, stringResource(R.string.player_chat), stringResource(R.string.player_chat), Modifier.focusRequester(first)) { onOpen(Panel.Chat) }
                PillAction(DesignR.drawable.ic_quality, qualityLabel, stringResource(R.string.player_quality)) { onOpen(Panel.Quality) }
                PillAction(DesignR.drawable.ic_info, null, stringResource(R.string.player_info)) { onOpen(Panel.Info) }
            }
        }
        when (layout) {
            // Mockups: at y 984 (beside) or 968 (over).
            ControlsLayout.Beside -> pill(Modifier.align(Alignment.TopEnd).padding(top = 984.px, end = pillEnd.px))
            ControlsLayout.OverWithChat -> pill(Modifier.align(Alignment.TopEnd).padding(top = 968.px, end = pillEnd.px))
            ControlsLayout.Full -> pill(Modifier.align(Alignment.BottomCenter).padding(bottom = (1080 - 968 - 84).px))
        }
        // Behind live the bar takes the focus, as on past broadcasts; live, the pill's first action does.
        val behind = live.position is LivePosition.Behind
        LaunchedEffect(panel, behind) { if (panel == Panel.None) runCatching { (if (behind) barFocus else first).requestFocus() } }
    }
}

/** What the live bar shows and does; the default is a stream that is live with no recording to rewind into. */
internal data class LiveBarState(
    val position: LivePosition = LivePosition.Live,
    val behindMs: Long = 0,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val canRewind: Boolean = false,
    val onRewind: (Long) -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onBackToLive: () -> Unit = {},
)

/** A control in the pill: light when focused; [label] always shown when given, else only the icon. */
@Composable
internal fun PillAction(icon: Int, label: String?, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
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
