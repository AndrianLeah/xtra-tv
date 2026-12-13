package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A panel on the right edge over the video (mockup "Quality sheet"), 479 px wide. */
@Composable
fun SidePanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .width(479.px)
            .fillMaxHeight()
            .background(XtraColors.Toolbar)
            .border(width = 1.px, color = XtraColors.Divider)
            .padding(horizontal = 40.px, vertical = 64.px),
        verticalArrangement = Arrangement.spacedBy(12.px),
    ) {
        Text(title, style = XtraType.display(44), color = XtraColors.Text)
        content()
    }
}
