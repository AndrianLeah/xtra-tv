package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign

/**
 * An empty or error state (mockups "nobody live", "can't reach Twitch"): icon circle, title, body, buttons.
 * 1000 px wide, not the mockup's 800: on the Shield the 44 px title wraps at 800.
 */
@Composable
fun StateMessage(icon: Int, title: String, body: String, modifier: Modifier = Modifier, buttons: @Composable RowScope.() -> Unit = {}) {
    Column(modifier.width(1000.px), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.px)) {
        Box(Modifier.size(104.px).background(XtraColors.IconCircle, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = XtraColors.Meta, modifier = Modifier.size(48.px))
        }
        Text(title, style = XtraType.display(44), color = XtraColors.Text, textAlign = TextAlign.Center)
        Text(body, style = XtraType.body(26), color = XtraColors.Secondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.px))
        Row(horizontalArrangement = Arrangement.spacedBy(16.px), content = buttons)
    }
}
