package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

// Show all (mockups "Search — results…"): the last place of a row that continues, as its row's own card with this
// chevron where the picture would be: [ChannelTileShowAll], [CategoryCardShowAll], [VideoCardShowAll].

/** The chevron, `icon/large`, in [tint]. */
@Composable
internal fun ShowAllChevron(tint: Color) {
    Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = tint, modifier = Modifier.size(XtraTheme.size.iconLarge))
}

/** A box art's or a preview's place: `surface-container-highest` with the chevron in the middle. */
@Composable
internal fun ShowAllPicture() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        ShowAllChevron(XtraTheme.colors.onSurfaceMeta)
    }
}
