package io.github.andrianleah.xtratv.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CategoryCard
import io.github.andrianleah.xtratv.core.designsystem.ChannelTile
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.GroupRow
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.TopNavigationBar
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.channelKey
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.videoKey
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.twitch.SearchResults
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Mockups "Search — results in groups…" and "Search · no results". Three groups, Channels, Categories and Videos, one row
 * each in Twitch's order; a group that continues ends its row with Show all ([shown]). The page scrolls down under the field.
 */
@Composable
fun SearchScreen(
    onChannel: (login: String) -> Unit,
    onCategory: (Category) -> Unit,
    onVideo: (Video) -> Unit,
    onShowAll: (query: String, SearchGroup) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    // What was opened last, so Back from the stream, the category, the video or Show all lands on it instead of on the field.
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    SearchContent(
        state, viewModel.text, lastOpened, viewModel::query,
        { lastOpened = channelKey(it); onChannel(it) }, { lastOpened = categoryKey(it.name); onCategory(it) }, viewModel::retry,
        recent, viewModel::clearRecent,
        onSearch = viewModel::searchNow,
        onVideo = { lastOpened = videoKey(it.id); onVideo(it) },
        onShowAll = { query, group -> lastOpened = allKey(group); onShowAll(query, group) },
        onRemember = viewModel::rememberSearch,
    )
}

internal fun categoryKey(name: String) = "category-$name"
internal fun allKey(group: SearchGroup) = "all-${group.name}"

/** A group's places in its row: the grids' columns of each kind of tile (channel tiles, box art, video cards). */
private const val ChannelPlaces = 7
private const val CategoryPlaces = 8
private const val VideoPlaces = 4

/** What a group's row shows: its [items], and Show all after them if [showAll]. */
internal data class ShownItems<T>(val items: List<T>, val showAll: Boolean)

/**
 * What the row of a group of [items] shows. A group with more items than [places], or that
 * continues ([more]: Twitch gave it a next page), shows its first `places − 1` and Show all last; otherwise all its
 * items. An empty group shows nothing, not even Show all.
 */
internal fun <T> shown(items: List<T>, places: Int, more: Boolean): ShownItems<T> = when {
    items.isEmpty() -> ShownItems(items, showAll = false)
    more || items.size > places -> ShownItems(items.take(places - 1), showAll = true)
    else -> ShownItems(items, showAll = false)
}

/** What the results show: each group's row, the first result (where Down from the field goes) and every key that can take the focus. */
private class ResultRows(results: SearchResults) {
    val channels = shown(results.channels, ChannelPlaces, SearchGroup.Channels in results.more)
    val categories = shown(results.categories, CategoryPlaces, SearchGroup.Categories in results.more)
    val videos = shown(results.videos, VideoPlaces, SearchGroup.Videos in results.more)

    val first: String? = channels.items.firstOrNull()?.let { channelKey(it.login) }
        ?: categories.items.firstOrNull()?.let { categoryKey(it.name) }
        ?: videos.items.firstOrNull()?.let { videoKey(it.id) }

    val keys: Set<String> = buildSet {
        channels.items.mapTo(this) { channelKey(it.login) }
        categories.items.mapTo(this) { categoryKey(it.name) }
        videos.items.mapTo(this) { videoKey(it.id) }
        if (channels.showAll) add(allKey(SearchGroup.Channels))
        if (categories.showAll) add(allKey(SearchGroup.Categories))
        if (videos.showAll) add(allKey(SearchGroup.Videos))
    }
}

/** The page without its view model, so tests can drive it with any state. */
@Composable
internal fun SearchContent(
    state: SearchState,
    text: String,
    lastOpened: String?,
    onText: (String) -> Unit,
    onChannel: (login: String) -> Unit,
    onCategory: (Category) -> Unit,
    onRetry: () -> Unit,
    recent: List<String> = emptyList(),
    onClearRecent: () -> Unit = {},
    onVideo: (Video) -> Unit = {},
    onShowAll: (query: String, SearchGroup) -> Unit = { _, _ -> },
    onRemember: (query: String) -> Unit = {},
    onSearch: (text: String) -> Unit = {},
) {
    val field = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val opened = remember { FocusRequester() }
    val firstRecent = remember { FocusRequester() }
    val showRecent = text.isBlank() && recent.isNotEmpty()
    val rows = remember(state) { (state as? SearchState.Results)?.let { ResultRows(it.results) } }
    // The search key's wish to focus the first result, for this text (trimmed), kept until the results for it land.
    var focusFor by remember { mutableStateOf<String?>(null) }
    val canReturn = rows != null && lastOpened != null && lastOpened in rows.keys
    val space = XtraTheme.space
    ScreenScaffold(
        // The field sits above content-top, under the title: it is part of the title's block.
        title = {
            Column {
                Text(stringResource(R.string.search_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(space.titleField))
                val keyboard = LocalSoftwareKeyboardController.current
                SearchField(
                    text, onText,
                    // The keyboard's search key: it closes and searches at once, and the focus goes to the best match, as Down
                    // does, when the results for this text are on screen or as soon as they land.
                    onSearch = { typed ->
                        keyboard?.hide()
                        if (typed.isNotBlank()) focusFor = typed.trim()
                        onSearch(typed)
                    },
                    modifier =
                    Modifier.fillMaxWidth().padding(end = space.page).focusRequester(field).testTag("search-field")
                        // Down goes to the best match, not to whichever card sits under the middle of the wide field.
                        .focusProperties {
                            if (showRecent) down = firstRecent else if (state is SearchState.Results) down = firstResult
                        },
                )
            }
        },
        navigation = { TopNavigationBar(SearchRoute) },
    ) {
        if (showRecent) {
            Box(Modifier.padding(top = space.resultsTop).fillMaxSize()) {
                RecentSearches(
                    recent, { onText(it); field.requestFocus() }, { onClearRecent(); field.requestFocus() }, firstRecent, field,
                )
            }
            return@ScreenScaffold
        }
        when (val current = state) {
            SearchState.Idle, SearchState.Searching -> Unit
            // The rows scroll up to just under the field: the viewport starts `grid-top` above the first label, room for a
            // focused card's container, as the grids leave it.
            is SearchState.Results -> Box(Modifier.padding(top = space.resultsTop - space.gridTop).fillMaxSize()) {
                // A search is remembered when one of its results or a Show all opens, never at each letter.
                Results(
                    rows ?: ResultRows(current.results),
                    onChannel = { onRemember(text); onChannel(it) },
                    onCategory = { onRemember(text); onCategory(it) },
                    onVideo = { onRemember(text); onVideo(it) },
                    onShowAll = { onRemember(text); onShowAll(text.trim(), it) },
                    first = firstResult, lastOpened = lastOpened.takeIf { canReturn }, opened = opened,
                )
            }
            is SearchState.NoResults -> FocusedMessage(
                title = stringResource(R.string.search_no_results, current.query), icon = DesignR.drawable.ic_search, top = space.stateField,
                body = stringResource(R.string.search_no_results_body),
            )
            // Takes no focus: it shows while the person types, and the field keeps it.
            SearchState.Unreachable -> FocusedMessage(
                title = stringResource(R.string.search_unreachable_title), icon = DesignR.drawable.ic_info, top = space.stateField,
                body = stringResource(R.string.search_unreachable_body), action = stringResource(R.string.search_retry), onAction = onRetry,
                actionSize = PillButtonSize.Regular, takeFocus = false,
            )
        }
    }
    LaunchedEffect(Unit) { (if (canReturn) opened else field).requestFocus() }
    // The wish is kept only while the text is the one searched, and ends with the answer for it.
    LaunchedEffect(focusFor, state, text) {
        val wanted = focusFor ?: return@LaunchedEffect
        when {
            text.trim() != wanted -> focusFor = null
            state is SearchState.Results && state.query == wanted -> {
                focusFor = null
                if (rows?.first != null) firstResult.requestFocus()
            }
            state is SearchState.NoResults && state.query == wanted -> focusFor = null
            state === SearchState.Unreachable -> focusFor = null
        }
    }
}

/**
 * Mockup "Field": the page's width, `field/height` high and round, a light ring when focused; OK opens the system keyboard.
 * Up and Down leave the field (to the top bar, to the results) whatever device sends them; Left and Right still move the cursor.
 */
@Composable
private fun SearchField(text: String, onText: (String) -> Unit, onSearch: (String) -> Unit, modifier: Modifier) {
    // [text] stays the one truth: what is typed goes up through [onText], and a new [text] from above comes down.
    val field = rememberTextFieldState(text)
    val shown by rememberUpdatedState(text)
    val typed by rememberUpdatedState(onText)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { if (it != shown) typed(it) } }
    LaunchedEffect(text) { if (field.text.toString() != text) field.setTextAndPlaceCursorAtEnd(text) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val space = XtraTheme.space
    BasicTextField(
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = XtraTheme.type.search.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { onText(field.text.toString()); onSearch(field.text.toString()) },
        interactionSource = interaction,
        modifier = modifier.onPreviewKeyEvent { event ->
            event.type == KeyEventType.KeyDown && when (event.key) {
                Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                else -> false
            }
        },
        decorator = { inner ->
            Row(
                Modifier.fillMaxWidth().height(XtraTheme.size.fieldHeight)
                    .background(colors.surfaceContainer, CircleShape)
                    .then(if (focused) Modifier.border(XtraTheme.size.fieldStroke, colors.onSurface, CircleShape) else Modifier)
                    .padding(horizontal = space.rowX),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space.iconLabel),
            ) {
                Icon(painterResource(DesignR.drawable.ic_search), contentDescription = null, tint = XtraTheme.colors.onSurfaceMeta, modifier = Modifier.size(XtraTheme.size.iconField))
                Box {
                    if (field.text.isEmpty()) Text(stringResource(R.string.search_hint), style = XtraTheme.type.search, color = colors.outline)
                    inner()
                }
            }
        },
    )
}

/**
 * The groups, one row each under its label: channel tiles `results-gap` apart, box art `results-category-column`, video
 * cards `grid-column` (the grids' columns). A video card shows the channel's name, its length and its age, no watched bar.
 */
@Composable
private fun Results(
    rows: ResultRows,
    onChannel: (String) -> Unit,
    onCategory: (Category) -> Unit,
    onVideo: (Video) -> Unit,
    onShowAll: (SearchGroup) -> Unit,
    first: FocusRequester,
    lastOpened: String?,
    opened: FocusRequester,
) {
    val now = remember { Instant.now() }
    fun focus(key: String) = Modifier
        .then(if (key == rows.first) Modifier.focusRequester(first) else Modifier)
        .then(if (key == lastOpened) Modifier.focusRequester(opened) else Modifier)
    fun showAll(group: SearchGroup) = Modifier.testTag(allKey(group)).then(focus(allKey(group)))
    val space = XtraTheme.space
    val (channels, allChannels) = rows.channels
    val (categories, allCategories) = rows.categories
    val (videos, allVideos) = rows.videos
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
    ) {
        if (channels.isNotEmpty()) {
            GroupLabel(SearchGroup.Channels, space.resultsLabel)
            Row(horizontalArrangement = Arrangement.spacedBy(space.resultsGap)) {
                channels.forEach { channel ->
                    FoundChannel(channel, { onChannel(channel.login) }, Modifier.testTag(channelKey(channel.login)).then(focus(channelKey(channel.login))))
                }
                if (allChannels) ShowAllTile(SearchGroup.Channels, { onShowAll(SearchGroup.Channels) }, showAll(SearchGroup.Channels))
            }
        }
        if (categories.isNotEmpty()) {
            if (channels.isNotEmpty()) Spacer(Modifier.height(space.resultsGroup))
            GroupLabel(SearchGroup.Categories, space.resultsCategories)
            Row(horizontalArrangement = Arrangement.spacedBy(space.resultsCategoryColumn)) {
                categories.forEach { category -> CategoryCard(category, { onCategory(category) }, focus(categoryKey(category.name))) }
                if (allCategories) ShowAllTile(SearchGroup.Categories, { onShowAll(SearchGroup.Categories) }, showAll(SearchGroup.Categories))
            }
        }
        if (videos.isNotEmpty()) {
            if (channels.isNotEmpty() || categories.isNotEmpty()) Spacer(Modifier.height(space.resultsGroup))
            GroupLabel(SearchGroup.Videos, space.resultsCategories)
            Row(horizontalArrangement = Arrangement.spacedBy(space.gridColumn)) {
                videos.forEach { video ->
                    FoundVideo(video, now, { onVideo(video) }, Modifier.testTag(videoKey(video.id)).then(focus(videoKey(video.id))))
                }
                if (allVideos) ShowAllTile(SearchGroup.Videos, { onShowAll(SearchGroup.Videos) }, showAll(SearchGroup.Videos))
            }
        }
    }
}

/** A channel found, here and on Show all: its tile, live with its viewers or offline. */
@Composable
internal fun FoundChannel(channel: ChannelResult, onClick: () -> Unit, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val viewers = channel.viewers
    ChannelTile(
        channel.displayName, channel.avatarUrl, channel.colorHex, channel.login,
        if (viewers != null) stringResource(R.string.search_live, formatViewers(viewers, locale)) else stringResource(R.string.search_offline),
        live = viewers != null, onClick = onClick, modifier = modifier,
    )
}

/** A video found, here and on Show all: the channel's name, its length and its age ([now] dates it), no watched bar. */
@Composable
internal fun FoundVideo(video: Video, now: Instant, onClick: () -> Unit, modifier: Modifier) {
    VideoCard(video, video.channelName, now, onClick, modifier)
}

/** A group's label in the results' label style, [below] above its row. */
@Composable
private fun GroupLabel(group: SearchGroup, below: Dp) {
    Text(stringResource(group.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(below))
}

/** The last searches under the empty field: two columns of four rows, newest first down the left one, and Clear below. */
@Composable
private fun RecentSearches(recent: List<String>, onPick: (String) -> Unit, onClear: () -> Unit, first: FocusRequester, field: FocusRequester) {
    val space = XtraTheme.space
    val lastOfFirstColumn = remember { FocusRequester() }
    val lastIndex = minOf(recent.size, RecentRowsPerColumn) - 1
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = space.page, end = space.page, bottom = space.gridBottom)) {
        Text(stringResource(R.string.search_recent), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(space.groupLabel))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(space.resultsGap)) {
            recent.chunked(RecentRowsPerColumn).forEachIndexed { column, searches ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(space.group)) {
                    searches.forEachIndexed { i, search ->
                        val index = column * RecentRowsPerColumn + i
                        GroupRow(
                            search, { onPick(search) },
                            Modifier.testTag("recent-$index")
                                .then(if (index == 0) Modifier.focusRequester(first) else Modifier)
                                .then(if (index == lastIndex) Modifier.focusRequester(lastOfFirstColumn) else Modifier)
                                // Up from a column's top row goes to the wide field, not to whatever the focus search finds.
                                .then(if (i == 0) Modifier.focusProperties { up = field } else Modifier),
                            first = i == 0, last = i == searches.lastIndex, icon = DesignR.drawable.ic_search,
                        )
                    }
                }
            }
            if (recent.size <= RecentRowsPerColumn) Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(space.groupTop))
        PillButton(stringResource(R.string.search_clear_recent), onClear, Modifier.testTag("clear-recent").focusProperties { up = lastOfFirstColumn }, size = PillButtonSize.Compact)
    }
}

private const val RecentRowsPerColumn = 4
