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

/**
 * Mockup "Following — Channels tab", and Browse's and a category's: a page's [Tabs], then the [pill] that opens its choices
 * `pills` after them, centred on the tabs (none when null; tag `choice-pill`). Up from below lands on the selected tab,
 * not on whichever is nearest, even from under the pill. [pillFocus] is the pill's: the panel it opens gives the focus
 * back to it on closing, so the caller keeps the pill while its panel is open. [selectedFocus] is the selected tab's.
 */
@Composable
fun TabsWithPill(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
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
        Tabs(labels, selected, onSelect, selectedFocus = selectedFocus)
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
