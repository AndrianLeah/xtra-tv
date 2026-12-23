package io.github.andrianleah.xtratv.feature.browse

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CategoryGrid
import io.github.andrianleah.xtratv.core.designsystem.CategoryGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.PagedContent
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TabsWithPill
import io.github.andrianleah.xtratv.core.designsystem.TopNavigationBar
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.choiceText
import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.designsystem.languageChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.rememberChoicesFocus
import io.github.andrianleah.xtratv.core.designsystem.streamOrderChoiceGroup
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.navigation.BrowseRoute
import io.github.andrianleah.xtratv.core.navigation.focusedLogin

/** [onStream]: a live stream and the list it was opened from. [lastWatched]: as in Following, the stream the player showed last. */
@Composable
fun BrowseScreen(
    onStream: (LiveStream, List<LiveStream>) -> Unit,
    onCategory: (Category) -> Unit,
    lastWatched: String? = null,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Each time Browse shows, Followed asks again, quietly (back from a category's page, one unfollowed there is gone), and so
    // do live streams a few minutes old.
    LifecycleResumeEffect(viewModel) {
        viewModel.start()
        onPauseOrDispose { }
    }
    BrowseContent(
        state = state,
        lastStream = viewModel.lastStream,
        lastWatched = lastWatched,
        lastCategory = viewModel.lastCategory,
        onTab = viewModel::select,
        onStream = { stream, list -> viewModel.openedStream(stream.login); onStream(stream, list) },
        onCategory = { viewModel.openedCategory(it.name); onCategory(it) },
        onRetry = viewModel::retry,
        onOrder = viewModel::chooseOrder,
        onLanguage = viewModel::pickLanguage,
        onMoreLive = viewModel::moreLive,
        onMoreCategories = viewModel::moreCategories,
    )
}

/**
 * Mockups "Browse — Live", "Browse — Order and language", "Browse — Live in Italiano", "Browse — categories", "Browse —
 * Followed", "Browse — follows no category" and "Browse — Live, the next channels …": Live · Categories · Followed (Followed
 * only while someone is signed in), the pill beside the tabs on Live, opening the panel. [onRetry] is Try again on the tab
 * shown, for its first page or its next one.
 */
@Composable
internal fun BrowseContent(
    state: BrowseState,
    lastStream: String?,
    lastCategory: String?,
    onTab: (BrowseTab) -> Unit,
    onStream: (LiveStream, List<LiveStream>) -> Unit,
    onCategory: (Category) -> Unit,
    onRetry: () -> Unit,
    onOrder: (StreamOrder) -> Unit = {},
    onLanguage: (StreamLanguage?) -> Unit = {},
    onMoreLive: () -> Unit = {},
    onMoreCategories: () -> Unit = {},
    lastWatched: String? = null,
) {
    val space = XtraTheme.space
    // A Followed tab saved while someone was signed in shows Live once nobody is.
    val tab = if (state.tab == BrowseTab.Followed && state.followed == null) BrowseTab.Live else state.tab
    val choices = rememberChoicesFocus()
    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(
            // The tabs sit above content-top, under the title: they are part of the title's block.
            title = {
                Column {
                    Text(stringResource(R.string.browse_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(space.titleTabs))
                    TabsWithPill(
                        tabs = if (state.followed == null) BrowseTab.entries - BrowseTab.Followed else BrowseTab.entries,
                        label = { stringResource(it.label) },
                        selected = tab,
                        onSelect = { choices.startOver { onTab(it) } },
                        pill = if (tab == BrowseTab.Live) choiceText(stringResource(state.order.label), languages = state.languages) else null,
                        onPill = choices::openPanel,
                        pillFocus = choices.pillFocus,
                        selectedFocus = choices.selectedTab,
                    )
                }
            },
            navigation = { TopNavigationBar(BrowseRoute) },
        ) {
            val retry = { choices.startOver(onRetry) }
            when (tab) {
                BrowseTab.Live -> TabContent(
                    state.live, choices.listTakesFocus, retry,
                    loading = { StreamGridSkeleton(top = space.gridTabs) },
                    empty = {
                        if (state.languages.isEmpty()) {
                            Message(stringResource(R.string.browse_empty), DesignR.drawable.ic_browse, choices.listTakesFocus)
                        } else {
                            Message(
                                stringResource(R.string.browse_none_in_languages, choiceText(languages = state.languages)), DesignR.drawable.ic_search, choices.listTakesFocus,
                                body = stringResource(R.string.browse_none_in_languages_body),
                                action = stringResource(DesignR.string.designsystem_all_languages), onAction = { choices.startOver { onLanguage(null) } },
                            )
                        }
                    },
                ) { streams, more ->
                    StreamGrid(
                        streams, focusedLogin(streams, lastWatched, lastStream), top = space.gridTabs, takeFocus = choices.listTakesFocus,
                        more = more, onMore = onMoreLive, moreFailed = stringResource(R.string.browse_more_failed_live), onRetryMore = onRetry,
                        onOpen = { onStream(it, streams) },
                    )
                }
                BrowseTab.Categories -> TabContent(
                    state.categories, choices.listTakesFocus, retry,
                    loading = { CategoryGridSkeleton(top = space.gridTabs) },
                    empty = { Message(stringResource(R.string.browse_empty), DesignR.drawable.ic_browse, choices.listTakesFocus) },
                ) { categories, more ->
                    CategoryGrid(
                        categories, lastCategory, onCategory, top = space.gridTabs, takeFocus = choices.listTakesFocus,
                        more = more, onMore = onMoreCategories, moreFailed = stringResource(R.string.browse_more_failed_categories), onRetryMore = onRetry,
                    )
                }
                BrowseTab.Followed -> TabContent(
                    state.followed ?: Paged.Loading, choices.listTakesFocus, retry,
                    loading = { CategoryGridSkeleton(top = space.gridTabs) },
                    empty = {
                        Message(
                            stringResource(R.string.browse_followed_none_title), DesignR.drawable.ic_browse, choices.listTakesFocus,
                            body = stringResource(R.string.browse_followed_none_body),
                            action = stringResource(R.string.browse_followed_none_action), actionIcon = DesignR.drawable.ic_browse,
                            onAction = { choices.startOver { onTab(BrowseTab.Categories) } },
                        )
                    },
                ) { categories, _ -> CategoryGrid(categories, lastCategory, onCategory, top = space.gridTabs, takeFocus = choices.listTakesFocus) }
            }
        }
        if (choices.choosing) {
            OrderAndLanguagePanel(state.order, state.languages, onOrder, onLanguage, onClose = choices::closePanel, Modifier.align(Alignment.TopEnd))
        }
    }
}

@get:StringRes
private val BrowseTab.label: Int
    get() = when (this) {
        BrowseTab.Live -> R.string.browse_live
        BrowseTab.Categories -> R.string.browse_categories
        BrowseTab.Followed -> R.string.browse_followed
    }

/** A tab's list: [loading]'s placeholders while it loads, then its items and what follows them, or a message. */
@Composable
private fun <T> TabContent(
    state: Paged<T>,
    takeFocus: Boolean,
    onRetry: () -> Unit,
    loading: @Composable () -> Unit,
    empty: @Composable () -> Unit,
    ready: @Composable (List<T>, More) -> Unit,
) {
    PagedContent(
        state,
        loading = loading,
        empty = empty,
        unreachable = {
            Message(
                stringResource(R.string.browse_unreachable_title), DesignR.drawable.ic_info, takeFocus,
                body = stringResource(R.string.browse_unreachable_body), action = stringResource(R.string.browse_retry), onAction = onRetry,
            )
        },
        ready = ready,
    )
}

/** A message under the tabs; its [action], if any, takes the focus when it shows if [takeFocus]. */
@Composable
private fun Message(
    title: String,
    icon: Int,
    takeFocus: Boolean,
    body: String = "",
    action: String? = null,
    actionIcon: Int? = null,
    onAction: () -> Unit = {},
) {
    FocusedMessage(
        title = title, icon = icon, top = XtraTheme.space.stateTabs, body = body,
        action = action, onAction = onAction, actionIcon = actionIcon, takeFocus = takeFocus,
    )
}

/**
 * Mockup "Browse — Order and language": the orders, then All languages, the app's language and the others by their own
 * names, Other last. A pick keeps it open; Back closes it.
 */
@Composable
private fun OrderAndLanguagePanel(
    order: StreamOrder,
    languages: Set<StreamLanguage>,
    onOrder: (StreamOrder) -> Unit,
    onLanguage: (StreamLanguage?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val orders = streamOrderChoiceGroup(order, onOrder)
    val languageRows = languageChoiceGroup(languages, onLanguage)
    ChoicePanel(stringResource(DesignR.string.designsystem_order_and_language), listOf(orders, languageRows), onClose, modifier)
}
