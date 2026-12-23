package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.Avatar
import io.github.andrianleah.xtratv.core.designsystem.ButtonGroup
import io.github.andrianleah.xtratv.core.designsystem.GroupButton
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.brandColor
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.watch.RaidState
import io.github.andrianleah.xtratv.feature.player.R

/**
 * Mockup "Raid — the countdown in the chat column, Stay here focused": "Raid · 0:42 left" (or "going now"), where the
 * raid goes (the channel's picture in its shape, its name, "Forza Horizon 5 · 1.1K viewers" on up to two lines), and
 * Stay here across the card, which keeps this stream. [focused]: Stay here is drawn focused without having the focus
 * (the controls are hidden, so OK presses it).
 */
@Composable
internal fun RaidCard(state: RaidState, nowMs: Long, focused: Boolean, onStay: () -> Unit, modifier: Modifier = Modifier) {
    val raid = state.raid
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val space = XtraTheme.space
    val locale = LocalConfiguration.current.locales[0]
    val head = if (state.going) stringResource(R.string.raid_going) else stringResource(R.string.raid_left, formatDuration(raid.leftSeconds(nowMs)))
    val viewers = raid.targetViewers?.let { stringResource(R.string.player_viewers, formatViewers(it, locale)) }
    val meta = categoryAndViewers(raid.targetCategory, viewers)
    val stay = stringResource(R.string.raid_stay)
    Column(modifier.testTag("raid-card").liveCardContainer().padding(space.liveCard), verticalArrangement = Arrangement.spacedBy(space.liveCardGap)) {
        Text(head, style = type.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Column(verticalArrangement = Arrangement.spacedBy(space.raidGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(space.raidGap), verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    raid.targetName, raid.targetPicture, size = XtraTheme.size.pictureMedium, brand = brandColor(null),
                    modifier = Modifier.testTag("raid-picture"), key = raid.targetLogin,
                )
                // The meta may take a second line rather than lose the count: the name (36) and two lines (2 × 26) fill the
                // picture's 88 with no gap between them, so the card keeps its height.
                Column {
                    Text(raid.targetName, style = type.titleMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (meta.isNotEmpty()) Text(meta, style = type.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            ButtonGroup(
                listOf(GroupButton(null, stay, stay, Modifier.fillMaxWidth().testTag("raid-stay"), highlighted = focused, onClick = onStay)),
                Modifier.fillMaxWidth(),
            )
        }
    }
}

/** A channel's [category] and its [viewers], as the caller writes them, as far as each is known: "Forza Horizon 5 · 1.1K viewers". */
internal fun categoryAndViewers(category: String?, viewers: String?): String = listOfNotNull(category, viewers).joinToString(" · ")
