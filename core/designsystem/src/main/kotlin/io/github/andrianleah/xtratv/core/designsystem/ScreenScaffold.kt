package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The page every screen shares: the [title] at the page margin, the top [navigation] at the top end and the [content]
 * under both, on the tokens (`space.page`, `titleTop`, `navTop`, `navEnd`, `contentTop`).
 */
@Composable
fun ScreenScaffold(
    title: @Composable () -> Unit,
    navigation: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val space = XtraTheme.space
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize().padding(top = space.contentTop), content = content)
        Box(Modifier.align(Alignment.TopStart).padding(start = space.page, top = space.titleTop)) { title() }
        Box(Modifier.align(Alignment.TopEnd).padding(top = space.navTop, end = space.navEnd)) { navigation() }
    }
}
