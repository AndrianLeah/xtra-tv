package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Round outside, tight inside (docs, "Material 3 Expressive", rule 4). In px, as everywhere. */
internal const val GROUP_INSIDE = 14f

/**
 * One of a group's buttons; [large] for the main action. [highlighted]: drawn light while no member of its group has the
 * focus, because the remote's OK presses it from elsewhere (the raid card's Stay here with the controls hidden).
 */
class GroupButton(
    val icon: Int?,
    val label: String?,
    val description: String,
    val modifier: Modifier = Modifier,
    val large: Boolean = false,
    val highlighted: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Buttons that go together: the one with focus turns light, round and wider, the others give it the room, so the group
 * keeps its width. A large one is taller and keeps its own rounded shape. A member made wider than its content (a
 * modifier's width) keeps its icon and label in the middle.
 */
@Composable
fun ButtonGroup(buttons: List<GroupButton>, modifier: Modifier = Modifier) {
    var focused by remember { mutableIntStateOf(-1) }
    val density = LocalDensity.current
    // md.sys.shape.corner.medium, in the px the shapes below are given in (two to a dp).
    val inside = with(density) { MaterialTheme.shapes.medium.topStart.toPx(Size.Zero, density) / density.density * 2f }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group), verticalAlignment = Alignment.CenterVertically) {
        buttons.forEachIndexed { index, button ->
            val here = focused == index
            val widen by animateFloatAsState(
                when {
                    here -> 1f
                    focused >= 0 && buttons.size > 1 -> -1f / (buttons.size - 1)
                    else -> 0f
                },
                MaterialTheme.motionScheme.fastSpatialSpec(), label = "width",
            )
            // Highlighted, it looks focused but takes no room from the others: nothing has moved.
            val lit = here || (focused < 0 && button.highlighted)
            val round by animateFloatAsState(if (lit) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
            val size = if (button.large) PillButtonSize.Large else PillButtonSize.Regular
            val content = pillContent(lit)
            val padding = if (button.large) XtraTheme.space.groupMemberLarge else XtraTheme.space.groupMember
            Row(
                button.modifier
                    .onFocusChanged { if (it.isFocused) focused = index else if (focused == index) focused = -1 }
                    .height(size.height)
                    .background(
                        pillContainer(lit),
                        if (button.large) MaterialTheme.shapes.largeIncreased else groupShape(index == 0, index == buttons.lastIndex, size.height.value, round, inside),
                    )
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = button.onClick)
                    .padding(horizontal = (padding + XtraTheme.space.groupGrow / 2 * widen).coerceAtLeast(0.dp)),
                horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (button.icon != null) {
                    Icon(
                        painterResource(button.icon), contentDescription = button.description, tint = content,
                        modifier = Modifier.size(if (button.large) XtraTheme.size.iconLarge else XtraTheme.size.iconMedium),
                    )
                }
                if (button.label != null) Text(button.label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
            }
        }
    }
}

/** The corners of a button in a row of them: [outside] at the group's ends, tight between; all [outside] as [round] goes to 1. */
internal fun groupShape(first: Boolean, last: Boolean, outside: Float, round: Float, inside: Float = GROUP_INSIDE): Shape {
    fun corner(end: Boolean) = (if (end) outside else inside + (outside - inside) * round).coerceIn(0f, outside).px
    return RoundedCornerShape(topStart = corner(first), bottomStart = corner(first), topEnd = corner(last), bottomEnd = corner(last))
}

/** The same for rows one under the other. */
fun groupRowShape(first: Boolean, last: Boolean, outside: Float, round: Float): Shape {
    fun corner(end: Boolean): Float = (if (end) ROW_OUTSIDE else ROW_INSIDE).let { it + (outside - it) * round }.coerceIn(0f, outside)
    return RoundedCornerShape(topStart = corner(first).px, topEnd = corner(first).px, bottomStart = corner(last).px, bottomEnd = corner(last).px)
}

private const val ROW_OUTSIDE = 36f
private const val ROW_INSIDE = 10f

/** The chosen one among a group's rows: a check in a shape. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChosenMark(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.size(XtraTheme.size.shapeChosen).clip(MaterialShapes.Cookie7Sided.toShape()).background(colors.primary), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(XtraTheme.size.iconSmall))
    }
}
