package io.github.andrianleah.xtratv.feature.player.chat

import io.github.andrianleah.xtratv.core.designsystem.formatPercent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.RaidState
import io.github.andrianleah.xtratv.feature.player.R
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.rememberTickingNow

// The channel's raid, poll and prediction, read-only, at the top of the chat column.

/** Which cards are collapsed, by poll or prediction id: the next one always opens whole. */
internal class CollapsedCards {
    private var ids by mutableStateOf(emptySet<String>())
    operator fun contains(id: String) = id in ids
    fun toggle(id: String) { ids = if (id in ids) ids - id else ids + id }
}

/**
 * The cards there are, the raid's first. [buttons]: the controls are shown and no panel, so the remote can collapse or
 * close a card and reach Stay here; [raidFocused]: the controls are hidden, so Stay here is drawn focused (OK presses it);
 * [stayFocus] gives Stay here the focus.
 */
@Composable
internal fun LiveCards(
    raid: RaidState?,
    poll: Poll?,
    prediction: Prediction?,
    collapsed: CollapsedCards,
    buttons: Boolean,
    raidFocused: Boolean,
    stayFocus: FocusRequester,
    onStay: () -> Unit,
    onClosePoll: () -> Unit,
    onClosePrediction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (raid == null && poll == null && prediction == null) return
    val now by rememberTickingNow()
    Column(modifier.testTag("live-cards"), verticalArrangement = Arrangement.spacedBy(XtraTheme.space.liveCardGap)) {
        // The card's one focusable is Stay here: what reaches the card reaches it.
        if (raid != null) RaidCard(raid, now.toEpochMilli(), raidFocused, onStay, Modifier.focusProperties { canFocus = buttons }.focusRequester(stayFocus))
        if (poll != null) PollCard(poll, now.toEpochMilli(), Modifier, poll.id in collapsed, buttons, { collapsed.toggle(poll.id) }, onClosePoll)
        if (prediction != null) {
            PredictionCard(prediction, now.toEpochMilli(), Modifier, prediction.id in collapsed, buttons, { collapsed.toggle(prediction.id) }, onClosePrediction)
        }
    }
}

/** Mockups "Player — poll in the chat" and "… poll collapsed". */
@Composable
internal fun PollCard(
    poll: Poll,
    nowMs: Long,
    modifier: Modifier,
    collapsed: Boolean,
    buttons: Boolean,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val total = poll.choices.sumOf { it.votes }
    val left = poll.endsAtMs?.takeIf { poll.status == PollStatus.Active }?.let { formatDuration((it - nowMs) / 1_000) }
    val over = if (poll.status != PollStatus.Active) stringResource(R.string.poll_ended) else null
    val leader = poll.choices.maxByOrNull { it.votes }
    LiveCard(
        kind = stringResource(R.string.poll), status = over ?: left?.let { stringResource(R.string.poll_time_left, it) }, shortStatus = over ?: left,
        good = false, title = poll.title, leader = leader?.let { "${it.title} ${percent(it.votes, total, locale)}" }, leaderGood = false,
        modifier = modifier, collapsed = collapsed, buttons = buttons, onCollapse = onCollapse, onClose = onClose,
    ) {
        Options {
            poll.choices.forEachIndexed { index, choice ->
                val leads = choice.id == leader?.id && total > 0
                val colors = MaterialTheme.colorScheme
                Share(
                    share(choice.votes, total), if (leads) colors.primary else XtraTheme.colors.pollShare,
                    height = if (poll.choices.size > 3) XtraTheme.size.pollOptionCompact else XtraTheme.size.pollOption,
                    index == 0, index == poll.choices.lastIndex, onShare = if (leads) colors.onPrimary else null,
                ) { color ->
                    Text(choice.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(percent(choice.votes, total, locale), style = MaterialTheme.typography.headlineSmall, color = color, maxLines = 1)
                }
            }
        }
        Text(
            pluralStringResource(R.plurals.poll_votes, total.quantity(), NumberFormat.getIntegerInstance(locale).format(total)),
            style = MaterialTheme.typography.bodySmall, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1,
        )
    }
}

/**
 * The card around both: kind and [status], the question and [content]; collapsed, one line with the [leader]. The
 * buttons stay in the same place either way, so collapsing keeps the focus.
 */
@Composable
internal fun LiveCard(
    kind: String,
    status: String?,
    shortStatus: String?,
    good: Boolean,
    title: String,
    leader: String?,
    leaderGood: Boolean,
    modifier: Modifier,
    collapsed: Boolean,
    buttons: Boolean,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val space = XtraTheme.space
    val meta = XtraTheme.colors.onSurfaceMeta
    Box(modifier.liveCardContainer()) {
        Column(
            Modifier.fillMaxWidth().padding(start = space.liveCard, end = space.liveCard, top = if (collapsed) space.liveCardGap else space.liveCard, bottom = if (collapsed) space.liveCardGap else space.liveCard),
            verticalArrangement = Arrangement.spacedBy(space.liveCardGap),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(space.liveCardHead)) {
                Row(
                    Modifier.fillMaxWidth().height(XtraTheme.size.liveCardButton).then(if (buttons) Modifier.padding(end = XtraTheme.size.liveCardButton * 2 + space.group * 2) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(space.cardLines), verticalAlignment = Alignment.CenterVertically,
                ) {
                    val second = if (collapsed) leader else status
                    Text(if (second != null) "$kind ·" else kind, style = MaterialTheme.typography.labelMedium, color = meta, maxLines = 1)
                    if (collapsed) {
                        Text(
                            leader.orEmpty(), Modifier.weight(1f), style = XtraTheme.type.chat(ChatTextSize.Medium.px).copy(fontWeight = FontWeight.Bold),
                            color = if (leaderGood) XtraTheme.colors.adFree else colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (!buttons && shortStatus != null) Text(shortStatus, style = MaterialTheme.typography.labelMedium, color = meta, maxLines = 1)
                    } else if (status != null) {
                        Text(
                            status, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = if (good) XtraTheme.colors.adFree else meta,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!collapsed) Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (!collapsed) content()
        }
        if (buttons) {
            Row(Modifier.align(Alignment.TopEnd).padding(top = space.liveCardGap, end = space.liveCard), horizontalArrangement = Arrangement.spacedBy(space.group)) {
                CardButton(
                    DesignR.drawable.ic_chevron, stringResource(if (collapsed) R.string.card_expand else R.string.card_collapse, kind),
                    Modifier.rotate(if (collapsed) 90f else -90f), onCollapse,
                )
                CardButton(DesignR.drawable.ic_close, stringResource(R.string.card_close, kind), Modifier, onClose)
            }
        }
    }
}

/** What every card sits on, across the column: `surface-container` in `extra-large` corners. */
@Composable
internal fun Modifier.liveCardContainer(): Modifier = fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.extraLarge)

@Composable
private fun CardButton(icon: Int, description: String, iconModifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(XtraTheme.size.liveCardButton).background(if (focused) colors.inverseSurface else colors.surfaceContainerHighest, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = if (focused) colors.inverseOnSurface else colors.onSecondaryContainer, modifier = iconModifier.size(XtraTheme.size.iconSmall))
    }
}

/** The options, close together as one group. */
@Composable
internal fun Options(content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) { content() }

/**
 * One option of the group: its share filled behind what [content] says, in the colour it is given: round at the
 * group's ends (`large`), tight between (`extra-small`). On a light share, [onShare] is the colour over it: what lies
 * across the share's end changes colour there, so all of it reads.
 */
@Composable
internal fun Share(
    share: Float,
    color: Color,
    height: Dp,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    onShare: Color? = null,
    content: @Composable RowScope.(Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shapes = MaterialTheme.shapes
    val shape = shapes.large.copy(
        topStart = if (first) shapes.large.topStart else shapes.extraSmall.topStart, topEnd = if (first) shapes.large.topEnd else shapes.extraSmall.topEnd,
        bottomStart = if (last) shapes.large.bottomStart else shapes.extraSmall.bottomStart, bottomEnd = if (last) shapes.large.bottomEnd else shapes.extraSmall.bottomEnd,
    )
    Box(modifier.fillMaxWidth().height(height).clip(shape).background(colors.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(color))
        ShareRow(Modifier) { content(colors.onSurface) }
        if (onShare != null) {
            // The same words once more, only where the share is; said once to a screen reader.
            ShareRow(
                Modifier.clearAndSetSemantics { }.drawWithContent { clipRect(right = size.width * share) { this@drawWithContent.drawContent() } }
                    .background(color),
            ) { content(onShare) }
        }
    }
}

@Composable
private fun ShareRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = XtraTheme.space.optionX),
    horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group), verticalAlignment = Alignment.CenterVertically, content = content,
)

internal fun share(part: Long, total: Long): Float = if (total > 0) (part.toFloat() / total).coerceIn(0f, 1f) else 0f

/** Rounded to the nearest, as Twitch shows shares. */
internal fun percent(part: Long, total: Long, locale: Locale): String = formatPercent((share(part, total) * 100).roundToInt(), locale)

/** As the quantity of a plural, and for [formatViewers]. */
internal fun Long.quantity(): Int = coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
