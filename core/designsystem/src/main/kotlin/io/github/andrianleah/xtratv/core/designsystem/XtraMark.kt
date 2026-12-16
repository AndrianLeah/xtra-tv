package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

/** A launcher shows 72 of the 108 units an icon is drawn on: the icon's own drawing, not a length of the page. */
private const val CANVAS = 108f / 72f

/**
 * The app's icon inside the app, as a launcher shows it: the beams cross the whole tile, from edge to edge. The tile's
 * corner (0.32 of its side) is the launcher mask's own geometry, so it stays with the tile at any size.
 */
@Composable
fun XtraMark(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(XtraTheme.colors.markBackground),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_mark), contentDescription = null, modifier = Modifier.requiredSize(size * CANVAS))
    }
}
