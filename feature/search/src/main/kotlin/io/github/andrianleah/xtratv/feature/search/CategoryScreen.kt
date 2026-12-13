package io.github.andrianleah.xtratv.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** A category's live streams: the same grid as Following, with the category's name as the title. */
@Composable
fun CategoryScreen(onOpen: (login: String) -> Unit, viewModel: CategoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Text(
            viewModel.title, style = XtraType.display(64), color = XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.absoluteOffset(116.px, 84.px).width(1688.px),
        )
        when (val current = state) {
            CategoryState.Loading -> StreamGridSkeleton()
            is CategoryState.Live -> StreamGrid(current.streams, null) { onOpen(it.login) }
            CategoryState.NobodyLive -> StateMessage(
                DesignR.drawable.ic_search, stringResource(R.string.category_none_title, viewModel.title), "",
                Modifier.absoluteOffset(460.px, 330.px),
            )
            CategoryState.Unreachable -> {
                val focus = remember { FocusRequester() }
                StateMessage(
                    DesignR.drawable.ic_info, stringResource(R.string.search_unreachable_title), stringResource(R.string.search_unreachable_body),
                    Modifier.absoluteOffset(460.px, 330.px),
                ) { PillButton(stringResource(R.string.search_retry), viewModel::load, Modifier.focusRequester(focus)) }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            }
        }
    }
}
