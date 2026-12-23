package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp

/**
 * Mockup "Following — Channels tab", and Browse's and a category's: a page's [Tabs], one for each of [tabs] under its
 * [label] (a tab left out moves no other: [selected] and [onSelect] speak of the tab, not of its place), then the [pill] that opens its choices
 * `pills` after them, centred on the tabs (none when null; tag `choice-pill`). Up from below lands on the selected tab,
 * not on whichever is nearest, even from under the pill. [pillFocus] is the pill's: the panel it opens gives the focus
 * back to it on closing, so the caller keeps the pill while its panel is open. [selectedFocus] is the selected tab's.
 */
@Composable
fun <T> TabsWithPill(
    tabs: List<T>,
    label: @Composable (T) -> String,
    selected: T,
    onSelect: (T) -> Unit,
    pill: String?,
    onPill: () -> Unit,
    pillFocus: FocusRequester,
    selectedFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .height(XtraTheme.size.tab)
            .focusProperties { onEnter = { if (requestedFocusDirection != FocusDirection.Enter) selectedFocus.requestFocus() } }
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tabs(tabs.map { label(it) }, tabs.indexOf(selected), { onSelect(tabs[it]) }, selectedFocus = selectedFocus)
        if (pill != null) {
            Spacer(Modifier.width(XtraTheme.space.pills))
            PillButton(
                pill, onPill,
                Modifier.wrapContentHeight(unbounded = true).testTag("choice-pill").focusRequester(pillFocus),
                icon = R.drawable.ic_quality,
            )
        }
    }
}

/**
 * Where a list's viewport starts under content-top, for a page whose [TabsWithPill] is at the top: where the tabs and their
 * pill end (the pill is taller than the tabs, centred on them) plus `grid-top`, so the cards scroll under both.
 */
@Composable
fun listTopUnderTabs(): Dp {
    val size = XtraTheme.size
    return XtraTheme.space.tabsTop + (size.tab + maxOf(size.tab, size.controlRegular)) / 2 + XtraTheme.space.gridTop
}
