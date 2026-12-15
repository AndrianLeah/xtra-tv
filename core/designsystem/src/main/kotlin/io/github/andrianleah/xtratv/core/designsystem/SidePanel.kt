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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties

/**
 * A panel on the right edge over the video (mockup "Quality sheet"), 479 px wide. Arrow keys stay inside it: the
 * controls under an open panel must not take focus (Back closes the panel).
 */
@Composable
fun SidePanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .width(479.px)
            .fillMaxHeight()
            .background(XtraColors.Toolbar)
            .border(width = 1.px, color = XtraColors.Divider)
            .padding(horizontal = 28.px, vertical = 56.px)
            .focusProperties {
                onExit = { if (requestedFocusDirection in ARROWS) cancelFocusChange() }
            }
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(6.px),
    ) {
        Text(title, style = XtraType.display(44), color = XtraColors.Text, modifier = Modifier.padding(bottom = 20.px))
        content()
    }
}

private val ARROWS = setOf(FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right)
