package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties

/**
 * A panel on the right edge over the video (mockup "Quality sheet"), `panel/width` wide. Arrow keys stay inside it: the
 * controls under an open panel must not take focus (Back closes the panel). [text]: the content is lines of text, not
 * rows: the first one follows the title at the group's gap, without the rows' `panel/title` space (Info).
 */
@Composable
fun SidePanel(title: String, modifier: Modifier = Modifier, text: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .width(XtraTheme.size.panelWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(width = XtraTheme.size.hairline, color = MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = XtraTheme.space.panelX, vertical = XtraTheme.space.panelTop)
            .focusProperties {
                onExit = { if (requestedFocusDirection in ARROWS) cancelFocusChange() }
            }
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, modifier = if (text) Modifier else Modifier.padding(bottom = XtraTheme.space.panelTitle))
        content()
    }
}

private val ARROWS = setOf(FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right)
