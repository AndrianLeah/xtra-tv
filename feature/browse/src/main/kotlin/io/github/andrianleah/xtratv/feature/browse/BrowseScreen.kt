package io.github.andrianleah.xtratv.feature.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CategoryGrid
import io.github.andrianleah.xtratv.core.designsystem.ChoiceGroup
import io.github.andrianleah.xtratv.core.designsystem.ChoicePanel
import io.github.andrianleah.xtratv.core.designsystem.ChoiceRow
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TabsWithPill
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.choiceText
import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.designsystem.panelLanguages
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.navigation.BrowseRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.twitch.Paged
import java.text.Collator
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** [onStream]: a live stream and the list it was opened from. [lastWatched]: as in Following, the stream the player showed last. */
@Composable
fun BrowseScreen(
    onStream: (LiveStream, List<LiveStream>) -> Unit,
    onCategory: (Category) -> Unit,
    lastWatched: String? = null,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Each time Browse shows, Followed asks again, quietly: back from a category's page, one unfollowed there is gone.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshFollowed()
        onPauseOrDispose { }
    }
    BrowseContent(
        state = state,
        lastStream = lastWatched ?: viewModel.lastStream,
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
) {
    val topNav = LocalTopNav.current
    val space = XtraTheme.space
    // A Followed tab saved while someone was signed in shows Live once nobody is.
    val tab = if (state.tab == BrowseTab.Followed && state.followed == null) BrowseTab.Live else state.tab
    var choosing by remember { mutableStateOf(false) }
    // The list takes the focus when it shows: on arrival, after a tab is pressed, and after a button in its place that
    // starts it over. Not once the panel has opened: a list reloading behind the panel leaves the focus in it, and closing
    // the panel puts the focus on the pill.
    var listTakesFocus by remember { mutableStateOf(true) }
    val pillFocus = remember { FocusRequester() }
    val selectedTab = remember { FocusRequester() }
    val closePanel = {
        pillFocus.requestFocus()
        choosing = false
    }
    val startOver = { action: () -> Unit ->
        listTakesFocus = true
        action()
    }
    Box(Modifier.fillMaxSize()) {
        ScreenScaffold(
            // The tabs sit above content-top, under the title: they are part of the title's block.
            title = {
                Column {
                    Text(stringResource(R.string.browse_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(space.titleTabs))
                    TabsWithPill(
                        labels = listOfNotNull(
                            stringResource(R.string.browse_live),
                            stringResource(R.string.browse_categories),
                            state.followed?.let { stringResource(R.string.browse_followed) },
                        ),
                        selected = tab.ordinal,
                        onSelect = { index -> startOver { onTab(BrowseTab.entries[index]) } },
                        pill = if (tab == BrowseTab.Live) choiceText(stringResource(state.order.label), languages = state.languages) else null,
                        onPill = {
                            listTakesFocus = false
                            choosing = true
                        },
                        pillFocus = pillFocus,
                        selectedFocus = selectedTab,
                    )
                }
            },
            navigation = {
                if (topNav.items.isNotEmpty()) {
                    TopNavigation(topNav.items, BrowseRoute, { topNav.navigate(it.route) }, person = topNav.person, onPerson = topNav.onPerson)
                }
            },
        ) {
            val retry = { startOver(onRetry) }
            when (tab) {
                BrowseTab.Live -> TabContent(
                    state.live, listTakesFocus, retry,
                    empty = {
                        if (state.languages.isEmpty()) {
                            Message(stringResource(R.string.browse_empty), DesignR.drawable.ic_browse, listTakesFocus)
                        } else {
                            Message(
                                stringResource(R.string.browse_none_in_languages, choiceText(languages = state.languages)), DesignR.drawable.ic_search, listTakesFocus,
                                body = stringResource(R.string.browse_none_in_languages_body),
                                action = stringResource(DesignR.string.designsystem_all_languages), onAction = { startOver { onLanguage(null) } },
                            )
                        }
                    },
                ) { streams, more ->
                    StreamGrid(
                        streams, lastStream, top = space.gridTabs, takeFocus = listTakesFocus,
                        more = more, onMore = onMoreLive, moreFailed = stringResource(R.string.browse_more_failed_live), onRetryMore = onRetry,
                        onOpen = { onStream(it, streams) },
                    )
                }
                BrowseTab.Categories -> TabContent(
                    state.categories, listTakesFocus, retry,
                    empty = { Message(stringResource(R.string.browse_empty), DesignR.drawable.ic_browse, listTakesFocus) },
                ) { categories, more ->
                    CategoryGrid(
                        categories, lastCategory, onCategory, top = space.gridTabs, takeFocus = listTakesFocus,
                        more = more, onMore = onMoreCategories, moreFailed = stringResource(R.string.browse_more_failed_categories), onRetryMore = onRetry,
                    )
                }
                BrowseTab.Followed -> TabContent(
                    state.followed.paged(), listTakesFocus, retry,
                    empty = {
                        Message(
                            stringResource(R.string.browse_followed_none_title), DesignR.drawable.ic_browse, listTakesFocus,
                            body = stringResource(R.string.browse_followed_none_body),
                            action = stringResource(R.string.browse_followed_none_action), actionIcon = DesignR.drawable.ic_browse,
                            onAction = { startOver { onTab(BrowseTab.Categories) } },
                        )
                    },
                ) { categories, _ -> CategoryGrid(categories, lastCategory, onCategory, top = space.gridTabs, takeFocus = listTakesFocus) }
            }
        }
        if (choosing) {
            OrderAndLanguagePanel(state.order, state.languages, onOrder, onLanguage, onClose = closePanel, Modifier.align(Alignment.TopEnd))
        }
    }
}

/** A tab's list: placeholders while it loads, then its items and what follows them, or a message. */
@Composable
private fun <T> TabContent(
    state: Paged<T>,
    takeFocus: Boolean,
    onRetry: () -> Unit,
    empty: @Composable () -> Unit,
    ready: @Composable (List<T>, More) -> Unit,
) {
    when (state) {
        Paged.Loading -> StreamGridSkeleton(top = XtraTheme.space.gridTabs)
        is Paged.Ready -> ready(state.items, state.more)
        Paged.Empty -> empty()
        Paged.Unreachable -> Message(
            stringResource(R.string.browse_unreachable_title), DesignR.drawable.ic_info, takeFocus,
            body = stringResource(R.string.browse_unreachable_body), action = stringResource(R.string.browse_retry), onAction = onRetry,
        )
    }
}

/** Followed, one list without pages, as the other tabs' lists; nothing while nobody is signed in. */
private fun TabState<Category>?.paged(): Paged<Category> = when (this) {
    null, TabState.Loading -> Paged.Loading
    is TabState.Ready -> Paged.Ready(items, More.End)
    TabState.Empty -> Paged.Empty
    TabState.Unreachable -> Paged.Unreachable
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
    val focus = remember { FocusRequester() }
    StateMessage(
        title = title,
        body = body,
        modifier = Modifier.padding(top = XtraTheme.space.stateTabs),
        content = { StateIcon(icon) },
        action = action?.let { text -> @Composable { PillButton(text, onAction, Modifier.focusRequester(focus), icon = actionIcon, size = PillButtonSize.Large) } },
    )
    if (action != null) LaunchedEffect(takeFocus) { if (takeFocus) focus.requestFocus() }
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
    val locale = LocalConfiguration.current.locales[0]
    val names = StreamLanguage.entries.associateWith { stringResource(it.label) }
    val shown = panelLanguages(StreamLanguage.of(locale), Collator.getInstance(locale)) { names.getValue(it) }
    val orders = ChoiceGroup(
        stringResource(DesignR.string.designsystem_order),
        StreamOrder.entries.map { ChoiceRow(ORDER + it.name, stringResource(it.label), it == order) },
    ) { key -> onOrder(StreamOrder.valueOf(key.removePrefix(ORDER))) }
    val all = ChoiceRow(ALL_LANGUAGES, stringResource(DesignR.string.designsystem_all_languages), languages.isEmpty())
    val languageRows = ChoiceGroup(
        stringResource(DesignR.string.designsystem_language),
        listOf(all) + shown.map { ChoiceRow(LANGUAGE + it.name, names.getValue(it), it in languages) },
    ) { key -> onLanguage(if (key == ALL_LANGUAGES) null else StreamLanguage.valueOf(key.removePrefix(LANGUAGE))) }
    ChoicePanel(stringResource(DesignR.string.designsystem_order_and_language), listOf(orders, languageRows), onClose, modifier)
}

/** The panel's row keys, unique across its groups. */
private const val ORDER = "order-"
private const val LANGUAGE = "lang-"
private const val ALL_LANGUAGES = "lang-all"
