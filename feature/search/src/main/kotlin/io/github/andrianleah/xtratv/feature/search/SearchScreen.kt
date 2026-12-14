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
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.CategoryCard
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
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
    var text by rememberSaveable { mutableStateOf("") }
    // The result opened last, so Back from the stream or category lands on it instead of on the field.
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    SearchContent(
        state, text, lastOpened, { text = it; viewModel.query(it) },
        { lastOpened = channelKey(it); onChannel(it) }, { lastOpened = categoryKey(it.name); onCategory(it) }, viewModel::retry,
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
) {
    val topNav = LocalTopNav.current
    val field = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val opened = remember { FocusRequester() }
    val canReturn = state is SearchState.Results && lastOpened != null &&
        (state.results.channels.any { channelKey(it.login) == lastOpened } || state.results.categories.any { categoryKey(it.name) == lastOpened })
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Text(stringResource(R.string.search_title), style = XtraType.display(64), color = XtraColors.Text, modifier = Modifier.absoluteOffset(116.px, 84.px))
        if (topNav.items.isNotEmpty()) {
            TopNavigation(
                topNav.items, SearchRoute, { topNav.navigate(it.route) }, Modifier.align(Alignment.TopEnd).padding(top = 92.px, end = 113.px),
                person = topNav.person, onPerson = topNav.onPerson,
            )
        }
        SearchField(
            text, onText,
            Modifier.absoluteOffset(116.px, 214.px).focusRequester(field).testTag("search-field")
                // Down goes to the best match, not to whichever card sits under the middle of the wide field.
                .focusProperties { if (state is SearchState.Results) down = firstResult },
        )
        Box(Modifier.padding(top = 354.px).fillMaxSize()) {
            when (val current = state) {
                SearchState.Idle, SearchState.Searching -> Unit
                is SearchState.Results -> Results(current, onChannel, onCategory, firstResult, lastOpened.takeIf { canReturn }, opened)
                is SearchState.NoResults -> StateMessage(
                    DesignR.drawable.ic_search,
                    stringResource(R.string.search_no_results, current.query),
                    stringResource(R.string.search_no_results_body),
                    Modifier.absoluteOffset(460.px, 116.px),
                )
                SearchState.Unreachable -> StateMessage(
                    DesignR.drawable.ic_info,
                    stringResource(R.string.search_unreachable_title),
                    stringResource(R.string.search_unreachable_body),
                    Modifier.absoluteOffset(460.px, 116.px),
                ) { PillButton(stringResource(R.string.search_retry), onRetry) }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { if (canReturn) opened.requestFocus() else field.requestFocus() } }
}

/**
 * Mockup "Field": 1688×96, radius 48, light stroke when focused; OK opens the system keyboard. Up and Down leave the
 * field (to the top bar, to the results) whatever device sends them; Left and Right still move the cursor.
 */
@Composable
private fun SearchField(text: String, onText: (String) -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    BasicTextField(
        value = text,
        onValueChange = onText,
        singleLine = true,
        textStyle = XtraType.body(30).copy(color = XtraColors.Text),
        cursorBrush = SolidColor(XtraColors.Text),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onText(text) }),
        interactionSource = interaction,
        modifier = modifier.onPreviewKeyEvent { event ->
            event.type == KeyEventType.KeyDown && when (event.key) {
                Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                else -> false
            }
        },
        decorationBox = { inner ->
            Row(
                Modifier.width(1688.px).height(96.px)
                    .background(Color(0xFF1E1E22), RoundedCornerShape(48.px))
                    .then(if (focused) Modifier.border(2.px, XtraColors.Text, RoundedCornerShape(48.px)) else Modifier)
                    .padding(horizontal = 36.px),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.px),
            ) {
                Icon(painterResource(DesignR.drawable.ic_search), contentDescription = null, tint = XtraColors.Meta, modifier = Modifier.size(34.px))
                Box {
                    if (text.isEmpty()) Text(stringResource(R.string.search_hint), style = XtraType.body(30), color = XtraColors.Tertiary)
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
    fun focus(isFirst: Boolean, key: String) = Modifier
        .then(if (isFirst) Modifier.focusRequester(first) else Modifier)
        .then(if (key == lastOpened) Modifier.focusRequester(opened) else Modifier)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 116.px, end = 116.px, bottom = 80.px),
        verticalArrangement = Arrangement.spacedBy(24.px),
    ) {
        if (state.results.channels.isNotEmpty()) {
            Text(stringResource(R.string.search_channels), style = XtraType.label(26), color = XtraColors.Secondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.px), verticalArrangement = Arrangement.spacedBy(16.px)) {
                channels.forEachIndexed { i, channel ->
                    ChannelResultCard(channel, { onChannel(channel.login) }, focus(i == 0, channelKey(channel.login)))
                }
            }
        }
        if (state.results.categories.isNotEmpty()) {
            Text(stringResource(R.string.search_categories), style = XtraType.label(26), color = XtraColors.Secondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(32.px), verticalArrangement = Arrangement.spacedBy(24.px)) {
                state.results.categories.forEachIndexed { i, category ->
                    CategoryCard(category, { onCategory(category) }, focus(i == 0 && channels.isEmpty(), categoryKey(category.name)))
                }
            }
        }
    }
}
