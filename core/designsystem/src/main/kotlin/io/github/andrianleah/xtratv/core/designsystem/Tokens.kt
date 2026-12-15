package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Every value comes from the mockups in design/xtra-tv.figcraft, drawn in px at 1920×1080. The Shield runs that
 * screen at density 2.0 (960×540 dp), so one mockup px is half a dp, and half an sp.
 */

/** A mockup length in px, as dp. */
val Number.px: Dp get() = (toFloat() / 2f).dp

/** A mockup font size in px, as sp. */
val Number.pxSp: TextUnit get() = (toFloat() / 2f).sp

object XtraColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF121214)
    val Toolbar = Color(0xFF141416)
    val Text = Color(0xFFEDEDF0)
    val OnLight = Color(0xFF111113)
    val Secondary = Color(0xFF8E8E96)
    val Tertiary = Color(0xFF6E6E76)
    val Meta = Color(0xFFA8A8B0)
    val Live = Color(0xFFE5484D)
    val ViewerDot = Color(0xFFFF4D6A)
    val AdFreeDot = Color(0xFF7EE2A8)
    val IconCircle = Color(0xFF1E1E22)
    val Divider = Color(0xFF1C1C20)
    val Chip = Color(0xFF1A1A1E)
    val ChipText = Color(0xFFC8C8D0)
    /** Where things are told apart by colour and have none of their own: people without a picture, the settings' sections. */
    val Several = listOf(Color(0xFFFFC85A), Color(0xFF8FD3B6), Color(0xFFFF9E80), Color(0xFF7CC4FF), Color(0xFFFF90B3))

    /** The app's own colour: the violet beam of its icon (design/icon). Every other tint of it comes from [AccentTones]. */
    val Accent = Color(0xFF7A3CFA)

    /** The icon's magenta beam: rare, and never beside [Live], whose red it is too near to. */
    val Highlight = Color(0xFFE637B6)

    /** A button in a group, without focus. */
    val GroupButton = Color(0xFF232327)

    /** A row in a group, on the black page. */
    val GroupRow = Color(0xFF1C1C20)

    /** A button on a dark surface (dialogs, the end of a video). */
    val ButtonOnSurface = Color(0xFF26262A)

    /** The "Past broadcast" badge. */
    val PastBadge = Color(0xFF3A3A40)
}

val Bricolage = FontFamily(Font(R.font.bricolage_grotesque_bold, FontWeight.Bold))
val Rethink = FontFamily(
    Font(R.font.rethink_sans_medium, FontWeight.Medium),
    Font(R.font.rethink_sans_semibold, FontWeight.SemiBold),
    Font(R.font.rethink_sans_bold, FontWeight.Bold),
)

private val Tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** Display: Bricolage Grotesque Bold. Body: Rethink Sans Medium. Label: Rethink Sans SemiBold. Sizes in mockup px. */
object XtraType {
    fun display(px: Int) = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = px.pxSp, lineHeightStyle = Tight)
    fun body(px: Int) = TextStyle(fontFamily = Rethink, fontWeight = FontWeight.Medium, fontSize = px.pxSp)
    fun label(px: Int) = TextStyle(fontFamily = Rethink, fontWeight = FontWeight.SemiBold, fontSize = px.pxSp)
    /** [style] with lines exactly [px] high, whatever the script: for cards, where a taller line would push the last one out. */
    fun lines(style: TextStyle, px: Int) = style.copy(lineHeight = px.pxSp, lineHeightStyle = Tight)

    fun bold(px: Int) = TextStyle(fontFamily = Rethink, fontWeight = FontWeight.Bold, fontSize = px.pxSp)
}
