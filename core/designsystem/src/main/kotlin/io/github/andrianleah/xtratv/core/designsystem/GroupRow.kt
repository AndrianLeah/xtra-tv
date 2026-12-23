package io.github.andrianleah.xtratv.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.lerp as lerpDp

/** What closes a row, after its value. */
sealed interface RowTrailing {
    data object None : RowTrailing

    /** There is more behind the row: a page, a list. */
    data object Chevron : RowTrailing

    /** A switch: [on] in the accent with a check in its thumb, off grey. */
    data class Switch(val on: Boolean) : RowTrailing

    /** The chosen one among the rows: a check in a shape, and the row in `chosen-container`. */
    data object Chosen : RowTrailing
}

/**
 * Rows that go together (mockup "Settings — Chat, Emotes focused"): round at the group's ends (`large`), tight
 * between (`small`), the [label] over them in the accent. A row does not find its place in the group: each [GroupRow]
 * is told by its caller (`first`, `last`), which is also what a lazy list does, one item at a time.
 */
@Composable
fun RowGroup(label: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        if (label != null) {
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = XtraTheme.space.sectionX, bottom = XtraTheme.space.groupLabel),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group), content = content)
    }
}

/**
 * One row of a [RowGroup]: [title] with an optional [detail] under it, a [value] and the [trailing] mark at the end.
 * [panel] is for the player's side panels: 80 high and 28 in from the sides instead of 88 and 36. The row with focus
 * turns into a pill in `primary-container`; OK presses it. [first] and [last] say whether the row begins and ends its
 * group (round ends; a lone row is round at both, a middle row passes both false). [selected] is for a row that is one of
 * several options: false for the ones not chosen; a [RowTrailing.Chosen] row is selected itself. A switch row says its
 * state; the localized "on" / "off" is the caller's, through [modifier]. [icon] goes before the title (a recent search's),
 * `icon/field` in size, in `on-surface-meta`, and in the title's colour when the row has the focus.
 */
@Composable
fun GroupRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    trailing: RowTrailing = RowTrailing.None,
    panel: Boolean = false,
    first: Boolean = true,
    last: Boolean = true,
    selected: Boolean? = null,
    @DrawableRes icon: Int? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val round by animateFloatAsState(if (focused) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
    val container = when {
        focused -> colors.primaryContainer
        trailing == RowTrailing.Chosen -> XtraTheme.colors.chosenContainer
        else -> colors.surfaceContainer
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (panel) XtraTheme.size.rowPanel else XtraTheme.size.row)
            .groupRowBackground(first, last, { round }, container, toPill = false)
            .semantics {
                val chosen = if (trailing == RowTrailing.Chosen) true else selected
                if (chosen != null) this.selected = chosen
                if (trailing is RowTrailing.Switch) {
                    role = Role.Switch
                    toggleableState = if (trailing.on) ToggleableState.On else ToggleableState.Off
                }
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (panel) XtraTheme.space.panelX else XtraTheme.space.rowX),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel),
    ) {
        if (icon != null) {
            Icon(
                painterResource(icon), contentDescription = null, tint = if (focused) colors.onPrimaryContainer else XtraTheme.colors.onSurfaceMeta,
                modifier = Modifier.testTag("row-icon").size(XtraTheme.size.iconField),
            )
        }
        TitleValueTrailing(Modifier.weight(1f), XtraTheme.space.iconLabel) {
        Column(Modifier.layoutId(RowPart.Title)) {
            Text(
                title, style = MaterialTheme.typography.titleMedium, color = if (focused) colors.onPrimaryContainer else colors.onSurface,
                maxLines = if (panel) 2 else 1, overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (value != null) {
            Text(
                value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId(RowPart.Value).testTag("row-value"),
            )
        }
        Box(Modifier.layoutId(RowPart.Trailing)) {
        when (trailing) {
            RowTrailing.None -> Unit
            RowTrailing.Chevron -> Icon(
                painterResource(R.drawable.ic_chevron), contentDescription = null, tint = colors.onSurfaceVariant,
                modifier = Modifier.testTag("row-chevron").size(XtraTheme.size.iconMedium),
            )
            is RowTrailing.Switch -> RowSwitch(trailing.on)
            RowTrailing.Chosen -> ChosenMark()
        }
        }
        }
    }
}

/**
 * The background of a row of a group, in [color]: its outside corners `large` (the group's ends, as [first] and [last] say),
 * its inside corners `small`. With [focus] going to 1 the inside corners grow to `large` ([toPill] false: a [GroupRow]'s
 * focus), or every corner to half the row's height, a pill ([toPill]: a [ScheduleRow]'s).
 *
 * It is `@Composable` because it reads `MaterialTheme.shapes` (the `large` and `small` corners) while composing. [focus] is
 * a lambda read only at draw time, so an animation redraws the row without recomposing it on every frame: do not turn it
 * back into a Float.
 */
@Composable
internal fun Modifier.groupRowBackground(first: Boolean, last: Boolean, focus: () -> Float, color: Color, toPill: Boolean): Modifier {
    val outside = MaterialTheme.shapes.large.topStart
    val inside = MaterialTheme.shapes.small.topStart
    return drawBehind {
        val round = focus().coerceIn(0f, 1f)
        val full = if (toPill) size.height / 2 else outside.toPx(size, this)
        val end = if (toPill) lerp(outside.toPx(size, this), full, round) else full
        val between = lerp(inside.toPx(size, this), full, round)
        val top = CornerRadius(if (first) end else between)
        val bottom = CornerRadius(if (last) end else between)
        drawOutline(Outline.Rounded(RoundRect(size.toRect(), top, top, bottom, bottom)), color)
    }
}

private enum class RowPart { Title, Value, Trailing }

/**
 * The row's inside: the trailing mark at the end, the title next to it at its natural width (it breaks between words
 * only when the row is too narrow for it, never inside one) and the value in what is left, at the end, on one line.
 */
@Composable
private fun TitleValueTrailing(modifier: Modifier, gap: Dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val total = constraints.maxWidth
        val trailing = measurables.firstOrNull { it.layoutId == RowPart.Trailing }?.measure(Constraints(maxWidth = total))
        val trailingWidth = trailing?.takeIf { it.width > 0 }?.let { it.width + gapPx } ?: 0
        val titleMeasurable = measurables.first { it.layoutId == RowPart.Title }
        val room = (total - trailingWidth).coerceAtLeast(0)
        val titleWidth = titleMeasurable.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(room)
        val title = titleMeasurable.measure(Constraints(maxWidth = titleWidth))
        val valueRoom = (room - title.width - gapPx).coerceAtLeast(0)
        val value = measurables.firstOrNull { it.layoutId == RowPart.Value }?.measure(Constraints(maxWidth = valueRoom))
        val height = maxOf(title.height, value?.height ?: 0, trailing?.height ?: 0)
        layout(total, height) {
            title.placeRelative(0, (height - title.height) / 2)
            trailing?.placeRelative(total - trailing.width, (height - trailing.height) / 2)
            value?.placeRelative(total - trailingWidth - value.width, (height - value.height) / 2)
        }
    }
}

/** The `switch` sizes: 84 × 48; on in `primary` with a check in its 36 thumb at the end, off in `surface-bright` with a 28 thumb at the start. */
@Composable
private fun RowSwitch(on: Boolean) {
    val colors = MaterialTheme.colorScheme
    val moved by animateFloatAsState(if (on) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "thumb")
    val size = XtraTheme.size
    val thumb: Dp = lerpDp(size.switchThumbOff, size.switchThumbOn, moved.coerceIn(0f, 1f))
    // The thumb sits an even margin from the track's end it is at: (height - thumb) / 2.
    val atStart = (size.switchHeight - size.switchThumbOff) / 2
    val atEnd = size.switchWidth - size.switchThumbOn - (size.switchHeight - size.switchThumbOn) / 2
    Box(
        Modifier.testTag("switch-track").size(size.switchWidth, size.switchHeight).background(if (on) colors.primary else colors.surfaceBright, CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(start = lerpDp(atStart, atEnd, moved.coerceIn(0f, 1f)))
                .testTag("switch-thumb")
                .size(thumb)
                .background(if (on) colors.onPrimary else colors.onSurfaceVariant, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.primary, modifier = Modifier.size(size.iconSmall))
        }
    }
}
