package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/*
 * Every value comes from the mockups in design/xtra-tv.figcraft, drawn in px at 1920×1080. The Shield runs that
 * screen at density 2.0 (960×540 dp), so one mockup px is half a dp, and half an sp.
 */

/** A mockup length in px, as dp. */
val Number.px: Dp get() = (toFloat() / 2f).dp

/** A length back in mockup px: for what is computed in px on the 1920×1080 frame (the video's place, a picture's size). */
val Dp.mockupPx: Int get() = (value * 2f).roundToInt()

/** A mockup font size in px, as sp. */
val Number.pxSp: TextUnit get() = (toFloat() / 2f).sp

val Bricolage = FontFamily(Font(R.font.bricolage_grotesque_bold, FontWeight.Bold))
val Rethink = FontFamily(
    Font(R.font.rethink_sans_medium, FontWeight.Medium),
    Font(R.font.rethink_sans_semibold, FontWeight.SemiBold),
    Font(R.font.rethink_sans_bold, FontWeight.Bold),
)

internal val Tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
