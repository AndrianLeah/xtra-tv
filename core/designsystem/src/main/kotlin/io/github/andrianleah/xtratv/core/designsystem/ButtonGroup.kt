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
import androidx.compose.ui.res.painterResource

/** Round outside, tight inside (docs, "Material 3 Expressive", rule 4). In px, as everywhere. */
internal const val GROUP_INSIDE = 14f

/** One of a group's buttons; [large] for the main action. */
class GroupButton(
    val icon: Int?,
    val label: String?,
    val description: String,
    val modifier: Modifier = Modifier,
    val large: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Buttons that go together: the one with focus turns light, round and wider, the others give it the room, so the group
 * keeps its width. A large one is taller and keeps its own rounded shape.
 */
@Composable
fun ButtonGroup(buttons: List<GroupButton>, modifier: Modifier = Modifier) {
    var focused by remember { mutableIntStateOf(-1) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.px), verticalAlignment = Alignment.CenterVertically) {
        buttons.forEachIndexed { index, button ->
            val here = focused == index
            val grow by animateFloatAsState(
                when {
                    here -> GROW / 2
                    focused >= 0 && buttons.size > 1 -> -GROW / 2 / (buttons.size - 1)
                    else -> 0f
                },
                MaterialTheme.motionScheme.fastSpatialSpec(), label = "width",
            )
            val round by animateFloatAsState(if (here) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "shape")
            val height = if (button.large) 104 else 80
            Row(
                button.modifier
                    .onFocusChanged { if (it.isFocused) focused = index else if (focused == index) focused = -1 }
                    .height(height.px)
                    .background(
                        if (here) XtraColors.Text else XtraColors.GroupButton,
                        if (button.large) RoundedCornerShape(34.px) else groupShape(index == 0, index == buttons.lastIndex, height / 2f, round),
                    )
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = button.onClick)
                    .padding(horizontal = ((if (button.large) 68 else if (button.label != null) 30 else 27) + grow).coerceAtLeast(0f).px),
                horizontalArrangement = Arrangement.spacedBy(14.px),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (button.icon != null) {
                    Icon(
                        painterResource(button.icon), contentDescription = button.description, tint = if (here) XtraColors.OnLight else XtraColors.ChipText,
                        modifier = Modifier.size(if (button.large) 52.px else 30.px),
                    )
                }
                if (button.label != null) Text(button.label, style = XtraType.label(24), color = if (here) XtraColors.OnLight else XtraColors.Text, maxLines = 1)
            }
        }
    }
}

/** How much wider the button with focus is. */
private const val GROW = 28f

/** The corners of a button in a row of them: [outside] at the group's ends, tight between; all [outside] as [round] goes to 1. */
internal fun groupShape(first: Boolean, last: Boolean, outside: Float, round: Float): Shape {
    fun corner(end: Boolean) = (if (end) outside else GROUP_INSIDE + (outside - GROUP_INSIDE) * round).coerceIn(0f, outside).px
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
    Box(modifier.size(44.px).clip(MaterialShapes.Cookie7Sided.toShape()).background(AccentTones.shape), contentAlignment = Alignment.Center) {
        Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = AccentTones.onShape, modifier = Modifier.size(24.px))
    }
}
