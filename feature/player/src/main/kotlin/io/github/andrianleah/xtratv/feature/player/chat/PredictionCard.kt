package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionOutcome
import io.github.andrianleah.xtratv.core.watch.PredictionStatus
import io.github.andrianleah.xtratv.feature.player.R
import java.text.NumberFormat
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Mockups "Player — prediction in the chat, locked" and "…, resolved": the poll card's own look, outcomes as a group of
 * shares in blue and pink, each with its points and people; the one that lost is dimmed.
 */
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
    val colors = MaterialTheme.colorScheme
    val total = prediction.outcomes.sumOf { it.points }
    val left = prediction.locksAtMs?.takeIf { prediction.status == PredictionStatus.Active }?.let { formatDuration((it - nowMs) / 1_000) }
    val winner = prediction.outcomes.find { it.id == prediction.winningOutcomeId }?.takeIf { prediction.status == PredictionStatus.Resolved }
    val locked = if (prediction.status == PredictionStatus.Locked) stringResource(R.string.prediction_locked) else null
    val wins = winner?.let { stringResource(R.string.prediction_wins, it.title) }
    val leader = prediction.outcomes.maxByOrNull { it.points }
    LiveCard(
        kind = stringResource(R.string.prediction), status = wins ?: locked ?: left?.let { stringResource(R.string.prediction_closes_in, it) },
        shortStatus = if (wins != null) null else locked ?: left, good = wins != null, title = prediction.title,
        leader = wins ?: leader?.let { "${it.title} ${percent(it.points, total, locale)}" }, leaderGood = wins != null,
        modifier = modifier, collapsed = collapsed, buttons = buttons, onCollapse = onCollapse, onClose = onClose,
    ) {
        val outcomes = shownOutcomes(prediction.outcomes, winner)
        Options {
            outcomes.forEachIndexed { index, outcome ->
                val lost = winner != null && outcome.id != winner.id
                val shareColor = if (outcome.color.equals("PINK", ignoreCase = true)) XtraTheme.colors.predictionPink else XtraTheme.colors.predictionBlue
                Share(
                    share(outcome.points, total), shareColor, height = XtraTheme.size.predictionOutcome, index == 0, index == outcomes.lastIndex,
                    Modifier.testTag("prediction-outcome").alpha(if (lost) XtraTheme.opacity.lost else 1f),
                ) { color ->
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                outcome.title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium, color = color,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (outcome.id == winner?.id) {
                                Icon(painterResource(DesignR.drawable.ic_check), stringResource(R.string.prediction_winner), tint = color, modifier = Modifier.size(XtraTheme.size.iconSmall))
                            }
                        }
                        val points = pluralStringResource(R.plurals.prediction_points, outcome.points.quantity(), formatViewers(outcome.points.quantity(), locale))
                        val people = pluralStringResource(R.plurals.prediction_people, outcome.users, NumberFormat.getIntegerInstance(locale).format(outcome.users))
                        Text("$points · $people", style = MaterialTheme.typography.bodySmall, color = colors.onSecondaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(percent(outcome.points, total, locale), style = MaterialTheme.typography.headlineSmall, color = color, maxLines = 1)
                }
            }
        }
        val more = prediction.outcomes.size - outcomes.size
        if (more > 0) {
            Text(pluralStringResource(R.plurals.prediction_more, more, more), style = MaterialTheme.typography.bodySmall, color = XtraTheme.colors.onSurfaceMeta, maxLines = 1)
        }
    }
}

/** Twitch allows ten outcomes, which would fill the chat: the [MAX_OUTCOMES] with most points, the winner always among them. */
private fun shownOutcomes(all: List<PredictionOutcome>, winner: PredictionOutcome?): List<PredictionOutcome> {
    if (all.size <= MAX_OUTCOMES) return all
    val byPoints = all.sortedByDescending { it.points }
    return (listOfNotNull(winner) + byPoints.filter { it.id != winner?.id }).take(MAX_OUTCOMES)
}

private const val MAX_OUTCOMES = 4
