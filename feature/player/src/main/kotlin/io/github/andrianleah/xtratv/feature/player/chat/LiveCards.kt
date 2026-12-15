package io.github.andrianleah.xtratv.feature.player.chat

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionOutcome
import io.github.andrianleah.xtratv.core.watch.PredictionStatus
import io.github.andrianleah.xtratv.feature.player.R
import kotlinx.coroutines.delay
import java.text.NumberFormat
import kotlin.math.roundToInt
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.accentOver

// The channel's poll and prediction, read-only, at the top of the chat column.

/** Which cards are collapsed, by poll or prediction id: the next one always opens whole. */
internal class CollapsedCards {
    private var ids by mutableStateOf(emptySet<String>())
    operator fun contains(id: String) = id in ids
    fun toggle(id: String) { ids = if (id in ids) ids - id else ids + id }
}

/** Both cards, when there are. [buttons]: the controls are shown, so the remote can collapse or close them. */
@Composable
internal fun LiveCards(
    poll: Poll?,
    prediction: Prediction?,
    collapsed: CollapsedCards,
    buttons: Boolean,
    onClosePoll: () -> Unit,
    onClosePrediction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (poll == null && prediction == null) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }
    Column(modifier.testTag("live-cards"), verticalArrangement = Arrangement.spacedBy(16.px)) {
        if (poll != null) PollCard(poll, now, Modifier, poll.id in collapsed, buttons, { collapsed.toggle(poll.id) }, onClosePoll)
        if (prediction != null) {
            PredictionCard(prediction, now, Modifier, prediction.id in collapsed, buttons, { collapsed.toggle(prediction.id) }, onClosePrediction)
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
    Card(
        kind = stringResource(R.string.poll), status = over ?: left?.let { stringResource(R.string.poll_time_left, it) }, shortStatus = over ?: left,
        good = false, title = poll.title, leader = leader?.let { "${it.title} ${percent(it.votes, total)}" }, leaderGood = false,
        modifier = modifier, collapsed = collapsed, buttons = buttons, onCollapse = onCollapse, onClose = onClose,
    ) {
        Options {
            poll.choices.forEachIndexed { index, choice ->
                val leads = choice.id == leader?.id && total > 0
                Share(
                    share(choice.votes, total), if (leads) AccentTones.shape else PollShare, height = if (poll.choices.size > 3) 58 else 68,
                    index == 0, index == poll.choices.lastIndex, onShare = if (leads) AccentTones.onShape else null,
                ) { color ->
                    Text(choice.title, Modifier.weight(1f), style = XtraType.label(24), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(percent(choice.votes, total), style = XtraType.display(28), color = color, maxLines = 1)
                }
            }
        }
        Text(
            pluralStringResource(R.plurals.poll_votes, total.quantity(), NumberFormat.getIntegerInstance(locale).format(total)),
            style = XtraType.body(20), color = XtraColors.Meta, maxLines = 1,
        )
    }
}

/** Mockups "Player — prediction in the chat, locked" and "…, resolved". */
@Composable
internal fun PredictionCard(
    prediction: Prediction,
    nowMs: Long,
    modifier: Modifier,
    collapsed: Boolean,
    buttons: Boolean,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val total = prediction.outcomes.sumOf { it.points }
    val left = prediction.locksAtMs?.takeIf { prediction.status == PredictionStatus.Active }?.let { formatDuration((it - nowMs) / 1_000) }
    val winner = prediction.outcomes.find { it.id == prediction.winningOutcomeId }?.takeIf { prediction.status == PredictionStatus.Resolved }
    val locked = if (prediction.status == PredictionStatus.Locked) stringResource(R.string.prediction_locked) else null
    val wins = winner?.let { stringResource(R.string.prediction_wins, it.title) }
    val leader = prediction.outcomes.maxByOrNull { it.points }
    Card(
        kind = stringResource(R.string.prediction), status = wins ?: locked ?: left?.let { stringResource(R.string.prediction_closes_in, it) },
        shortStatus = if (wins != null) null else locked ?: left, good = wins != null, title = prediction.title,
        leader = wins ?: leader?.let { "${it.title} ${percent(it.points, total)}" }, leaderGood = wins != null,
        modifier = modifier, collapsed = collapsed, buttons = buttons, onCollapse = onCollapse, onClose = onClose,
    ) {
        val outcomes = shownOutcomes(prediction.outcomes, winner)
        Options { outcomes.forEachIndexed { index, outcome ->
            val lost = winner != null && outcome.id != winner.id
            Share(share(outcome.points, total), if (outcome.color.equals("PINK", ignoreCase = true)) PinkShare else BlueShare, height = 80, index == 0, index == outcomes.lastIndex, Modifier.alpha(if (lost) 0.45f else 1f)) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.px), verticalAlignment = Alignment.CenterVertically) {
                        Text(outcome.title, Modifier.weight(1f, fill = false), style = XtraType.label(22), color = XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (outcome.id == winner?.id) {
                            Icon(painterResource(DesignR.drawable.ic_check), stringResource(R.string.prediction_winner), tint = XtraColors.Text, modifier = Modifier.size(24.px))
                        }
                    }
                    val points = pluralStringResource(R.plurals.prediction_points, outcome.points.quantity(), formatViewers(outcome.points.quantity(), locale))
                    val people = pluralStringResource(R.plurals.prediction_people, outcome.users, NumberFormat.getIntegerInstance(locale).format(outcome.users))
                    Text("$points · $people", style = XtraType.body(20), color = XtraColors.ChipText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(percent(outcome.points, total), style = XtraType.display(28), color = XtraColors.Text, maxLines = 1)
            }
        } }
        val more = prediction.outcomes.size - outcomes.size
        if (more > 0) Text(pluralStringResource(R.plurals.prediction_more, more, more), style = XtraType.body(20), color = XtraColors.Meta, maxLines = 1)
    }
}

/** Twitch allows ten outcomes, which would fill the chat: the [MAX_OUTCOMES] with most points, the winner always among them. */
private fun shownOutcomes(all: List<PredictionOutcome>, winner: PredictionOutcome?): List<PredictionOutcome> {
    if (all.size <= MAX_OUTCOMES) return all
    val byPoints = all.sortedByDescending { it.points }
    return (listOfNotNull(winner) + byPoints.filter { it.id != winner?.id }).take(MAX_OUTCOMES)
}

/**
 * The card around both: kind and [status], the question and [content]; collapsed, one line with the [leader]. The
 * buttons stay in the same place either way, so collapsing keeps the focus.
 */
@Composable
private fun Card(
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
    Box(modifier.fillMaxWidth().background(XtraColors.Chip, RoundedCornerShape(40.px))) {
        val buttonsWidth = if (buttons) 100 else 0
        Column(
            Modifier.fillMaxWidth().padding(start = 24.px, end = 24.px, top = 16.px, bottom = if (collapsed) 16.px else 24.px),
            verticalArrangement = Arrangement.spacedBy(10.px),
        ) {
            Row(
                Modifier.fillMaxWidth().height(40.px).padding(end = buttonsWidth.px),
                horizontalArrangement = Arrangement.spacedBy(7.px), verticalAlignment = Alignment.CenterVertically,
            ) {
                val second = if (collapsed) leader else status
                Text(if (second != null) "$kind ·" else kind, style = XtraType.label(20), color = XtraColors.Meta, maxLines = 1)
                if (collapsed) {
                    Text(
                        leader.orEmpty(), Modifier.weight(1f), style = XtraType.bold(22), color = if (leaderGood) XtraColors.AdFreeDot else XtraColors.Text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (!buttons && shortStatus != null) Text(shortStatus, style = XtraType.label(20), color = XtraColors.Meta, maxLines = 1)
                } else if (status != null) {
                    Text(
                        status, Modifier.weight(1f), style = XtraType.label(20), color = if (good) XtraColors.AdFreeDot else XtraColors.Meta,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!collapsed) {
                Text(title, style = XtraType.bold(24), color = XtraColors.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                content()
            }
        }
        if (buttons) {
            Row(Modifier.align(Alignment.TopEnd).padding(top = 16.px, end = 22.px), horizontalArrangement = Arrangement.spacedBy(8.px)) {
                CardButton(
                    DesignR.drawable.ic_chevron, stringResource(if (collapsed) R.string.card_expand else R.string.card_collapse, kind),
                    Modifier.rotate(if (collapsed) 90f else -90f), onCollapse,
                )
                CardButton(DesignR.drawable.ic_close, stringResource(R.string.card_close, kind), Modifier, onClose)
            }
        }
    }
}

@Composable
private fun CardButton(icon: Int, description: String, iconModifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        Modifier.size(40.px).background(if (focused) XtraColors.Text else ButtonOnCard, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), description, tint = if (focused) XtraColors.OnLight else XtraColors.ChipText, modifier = iconModifier.size(24.px))
    }
}

/** The options, close together as one group. */
@Composable
private fun Options(content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.px)) { content() }

/**
 * One option of the group: its share filled behind what [content] says, in the colour it is given. On a light share,
 * [onShare] is the colour over it: what lies across the share's end changes colour there, so all of it reads.
 */
@Composable
private fun Share(
    share: Float,
    color: Color,
    height: Int,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    onShare: Color? = null,
    content: @Composable RowScope.(Color) -> Unit,
) {
    Box(modifier.fillMaxWidth().height(height.px).clip(RoundedCornerShape(topStart = ends(first), topEnd = ends(first), bottomStart = ends(last), bottomEnd = ends(last))).background(XtraColors.ButtonOnSurface)) {
        Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(color))
        ShareRow(Modifier) { content(XtraColors.Text) }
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
    modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 16.px),
    horizontalArrangement = Arrangement.spacedBy(12.px), verticalAlignment = Alignment.CenterVertically, content = content,
)

private fun ends(end: Boolean) = if (end) 26.px else 8.px

private fun share(part: Long, total: Long): Float = if (total > 0) (part.toFloat() / total).coerceIn(0f, 1f) else 0f

private fun percent(part: Long, total: Long): String = "${(share(part, total) * 100).roundToInt()}%"

/** As the quantity of a plural, and for [formatViewers]. */
private fun Long.quantity(): Int = coerceIn(0, Int.MAX_VALUE.toLong()).toInt()

private const val MAX_OUTCOMES = 4
private val PollShare = accentOver(0.45f)
private val BlueShare = Color(0xFF2450A8)
private val PinkShare = Color(0xFF9C2462)
private val ButtonOnCard = Color(0xFF2E2E33)
