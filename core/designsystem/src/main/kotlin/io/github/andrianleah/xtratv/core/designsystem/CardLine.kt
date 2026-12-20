package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

/**
 * One line of a card's text (the video, stream and category cards') in a slot as tall as its style's line height. A Japanese or Chinese line is taller than that
 * (the fallback font's own height), and a [Text] given less room than it needs clips its last line: here the line is
 * measured whole and anchored to the slot's bottom, so the extra grows upward into the gap above and the card keeps its 398 × 302.
 */
@Composable
internal fun CardLine(text: String, style: TextStyle, color: Color) {
    val slot = with(LocalDensity.current) { style.lineHeight.toDp() }
    Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.height(slot).wrapContentHeight(Alignment.Bottom, unbounded = true))
}
