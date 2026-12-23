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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt

/**
 * One of a group's buttons. [highlighted]: drawn light while no member of its group has the
 * focus, because the remote's OK presses it from elsewhere (the raid card's Stay here with the controls hidden).
 * [id] keeps it the same button when others come or go before it: give one to every member of a group whose members
 * change; without one a button is known by its place.
 */
class GroupButton(
    val icon: Int?,
    val label: String?,
    val description: String,
    val modifier: Modifier = Modifier,
    val highlighted: Boolean = false,
    val id: Any? = null,
    val onClick: () -> Unit,
)

/**
 * Buttons that go together: the one with focus turns light, round and wider, the others give it the room, so the group
 * keeps its width, to the px and on every frame of the change. The first is round on its outside corners only, the last
 * likewise. A member made wider than its content (a modifier's width) keeps its icon and label in the middle.
 */
@Composable
fun ButtonGroup(buttons: List<GroupButton>, modifier: Modifier = Modifier) {
    var focusedId by remember { mutableStateOf<Any?>(null) }
    val ids = buttons.mapIndexed { index, button -> button.id ?: index }
    val focused = ids.indexOf(focusedId)
    val density = LocalDensity.current
    val inside = groupInside()
    val widen = ids.mapIndexed { index, id ->
        key(id) {
            animateFloatAsState(
                when {
                    focused == index -> 1f
                    focused >= 0 && buttons.size > 1 -> -1f / (buttons.size - 1)
                    else -> 0f
                },
                MaterialTheme.motionScheme.fastSpatialSpec(), label = "width",
            ).value
        }
    }
    // Each member's room beyond its rest, in whole px: `group-grow` for the one with focus, a share of it less for the
    // others. Rounded one by one they would not add up to nothing, so one member without the focus takes the remainder.
    val grown = with(density) { widen.map { (XtraTheme.space.groupGrow.toPx() * it).roundToInt() } }.toMutableList()
    if (buttons.size > 1) {
        val absorbs = if (focused == buttons.lastIndex) buttons.lastIndex - 1 else buttons.lastIndex
        grown[absorbs] -= grown.sum()
    }
    val rest = with(density) { XtraTheme.space.groupMember.roundToPx() }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.group), verticalAlignment = Alignment.CenterVertically) {
        buttons.forEachIndexed { index, button ->
            key(ids[index]) {
                val here = focused == index
                // Highlighted, it looks focused but takes no room from the others: nothing has moved.
                val lit = here || (focused < 0 && button.highlighted)
                val round by animateFloatAsState(if (lit) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
                val size = PillButtonSize.Regular
                val content = pillContent(lit)
                val sides = (rest * 2 + grown[index]).coerceAtLeast(0)
                Row(
                    button.modifier
                        .onFocusChanged { if (it.isFocused) focusedId = ids[index] else if (focusedId == ids[index]) focusedId = null }
                        .height(size.height)
                        .background(pillContainer(lit), groupShape(index == 0, index == buttons.lastIndex, size.height.value, round, inside))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = button.onClick)
                        .padding(start = with(density) { (sides / 2).toDp() }, end = with(density) { (sides - sides / 2).toDp() }),
                    horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (button.icon != null) {
                        Icon(
                            painterResource(button.icon), contentDescription = button.description, tint = content,
                            modifier = Modifier.size(XtraTheme.size.iconMedium),
                        )
                    }
                    // A label that is the button's name is read once, as the icon's description.
                    if (button.label != null) {
                        val again = button.icon != null && button.label == button.description
                        Text(button.label, if (again) Modifier.semantics { hideFromAccessibility() } else Modifier, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** The corners of a button in a row of them: [outside] at the group's ends, tight between; all [outside] as [round] goes to 1. */
internal fun groupShape(first: Boolean, last: Boolean, outside: Float, round: Float, inside: Float): Shape {
    fun corner(end: Boolean) = (if (end) outside else inside + (outside - inside) * round).coerceIn(0f, outside).px
    return RoundedCornerShape(topStart = corner(first), bottomStart = corner(first), topEnd = corner(last), bottomEnd = corner(last))
}

/** A group's inner corners, md.sys.shape.corner.medium, in the px [groupShape] is given in (two to a dp). */
@Composable
internal fun groupInside(): Float {
    val density = LocalDensity.current
    return with(density) { MaterialTheme.shapes.medium.topStart.toPx(Size.Zero, density) / density.density * 2f }
}

/** The chosen one among a group's rows: a check in a shape. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChosenMark(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.size(XtraTheme.size.shapeChosen).clip(MaterialShapes.Cookie7Sided.toShape()).background(colors.primary), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(XtraTheme.size.iconSmall))
    }
}
