package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource

/**
 * The app's mark in the middle of a black screen: the same picture, in the same place, as the window Android shows
 * while the app starts (`opening_window`), so going from one to the other is not seen.
 */
@Composable
fun OpeningMark(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(XtraColors.Background), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.opening_mark), contentDescription = null, modifier = Modifier.testTag("opening-mark"))
    }
}
