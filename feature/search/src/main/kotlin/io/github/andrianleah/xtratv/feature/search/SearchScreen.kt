package io.github.andrianleah.xtratv.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CategoryCard
import io.github.andrianleah.xtratv.core.designsystem.ChannelTile
import io.github.andrianleah.xtratv.core.designsystem.GroupRow
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Mockups "Search · results" and "Search · no results". Results wrap onto rows instead of scrolling sideways
 * (Andrian's rule: no carousel rows); the page scrolls down.
 */
@Composable
fun SearchScreen(onChannel: (login: String) -> Unit, onCategory: (Category) -> Unit, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    // The result opened last, so Back from the stream or category lands on it instead of on the field.
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    SearchContent(
        state, text, lastOpened, { text = it; viewModel.query(it) },
        { lastOpened = channelKey(it); onChannel(it) }, { lastOpened = categoryKey(it.name); onCategory(it) }, viewModel::retry,
        recent, viewModel::clearRecent,
    )
}

internal fun channelKey(login: String) = "channel-$login"
internal fun categoryKey(name: String) = "category-$name"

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
) {
    val topNav = LocalTopNav.current
    val field = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val opened = remember { FocusRequester() }
    val firstRecent = remember { FocusRequester() }
    val showRecent = text.isBlank() && recent.isNotEmpty()
    val canReturn = state is SearchState.Results && lastOpened != null &&
        (state.results.channels.any { channelKey(it.login) == lastOpened } || state.results.categories.any { categoryKey(it.name) == lastOpened })
    val space = XtraTheme.space
    ScreenScaffold(
        // The field sits above content-top, under the title: it is part of the title's block.
        title = {
            Column {
                Text(stringResource(R.string.search_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(space.titleField))
                SearchField(
                    text, onText,
                    Modifier.fillMaxWidth().padding(end = space.page).focusRequester(field).testTag("search-field")
                        // Down goes to the best match, not to whichever card sits under the middle of the wide field.
                        .focusProperties {
                            if (showRecent) down = firstRecent else if (state is SearchState.Results) down = firstResult
                        },
                )
            }
        },
        navigation = {
            if (topNav.items.isNotEmpty()) {
                TopNavigation(topNav.items, SearchRoute, { topNav.navigate(it.route) }, person = topNav.person, onPerson = topNav.onPerson)
            }
        },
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
            is SearchState.Results -> Box(Modifier.padding(top = space.resultsTop).fillMaxSize()) {
                Results(current, onChannel, onCategory, firstResult, lastOpened.takeIf { canReturn }, opened)
            }
            is SearchState.NoResults -> StateMessage(
                title = stringResource(R.string.search_no_results, current.query),
                body = stringResource(R.string.search_no_results_body),
                modifier = Modifier.padding(top = space.stateField),
                content = { StateIcon(DesignR.drawable.ic_search) },
            )
            SearchState.Unreachable -> StateMessage(
                title = stringResource(R.string.search_unreachable_title),
                body = stringResource(R.string.search_unreachable_body),
                modifier = Modifier.padding(top = space.stateField),
                content = { StateIcon(DesignR.drawable.ic_info) },
                action = { PillButton(stringResource(R.string.search_retry), onRetry) },
            )
        }
    }
    LaunchedEffect(Unit) { (if (canReturn) opened else field).requestFocus() }
}

/**
 * Mockup "Field": the page's width, `field/height` high and round, a light ring when focused; OK opens the system keyboard.
 * Up and Down leave the field (to the top bar, to the results) whatever device sends them; Left and Right still move the cursor.
 */
@Composable
private fun SearchField(text: String, onText: (String) -> Unit, modifier: Modifier) {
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
        onKeyboardAction = { onText(field.text.toString()) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Results(
    state: SearchState.Results,
    onChannel: (String) -> Unit,
    onCategory: (Category) -> Unit,
    first: FocusRequester,
    lastOpened: String?,
    opened: FocusRequester,
) {
    val channels = state.results.channels
    val locale = LocalConfiguration.current.locales[0]
    fun focus(isFirst: Boolean, key: String) = Modifier
        .then(if (isFirst) Modifier.focusRequester(first) else Modifier)
        .then(if (key == lastOpened) Modifier.focusRequester(opened) else Modifier)
    val space = XtraTheme.space
    val label = MaterialTheme.typography.labelLarge
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = space.page, end = space.page, bottom = space.gridBottom)) {
        if (state.results.channels.isNotEmpty()) {
            Text(stringResource(R.string.search_channels), style = label, color = labelColor)
            Spacer(Modifier.height(space.resultsLabel))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(space.resultsGap), verticalArrangement = Arrangement.spacedBy(space.resultsGap)) {
                channels.forEachIndexed { i, channel ->
                    val viewers = channel.viewers
                    ChannelTile(
                        channel.displayName, channel.avatarUrl, channel.colorHex, channel.login,
                        if (viewers != null) stringResource(R.string.search_live, formatViewers(viewers, locale)) else stringResource(R.string.search_offline),
                        live = viewers != null, onClick = { onChannel(channel.login) },
                        modifier = Modifier.testTag(channelKey(channel.login)).then(focus(i == 0, channelKey(channel.login))),
                    )
                }
            }
        }
        if (state.results.categories.isNotEmpty()) {
            if (channels.isNotEmpty()) Spacer(Modifier.height(space.resultsGroup))
            Text(stringResource(R.string.search_categories), style = label, color = labelColor)
            Spacer(Modifier.height(space.resultsCategories))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(space.resultsCategoryColumn), verticalArrangement = Arrangement.spacedBy(space.resultsCategoryRow)) {
                state.results.categories.forEachIndexed { i, category ->
                    CategoryCard(category, { onCategory(category) }, focus(i == 0 && channels.isEmpty(), categoryKey(category.name)))
                }
            }
        }
    }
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
