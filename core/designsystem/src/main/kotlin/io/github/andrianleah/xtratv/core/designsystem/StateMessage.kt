@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign

/**
 * An empty or error state (mockup "Following — can't reach Twitch"): an icon in one large shape, title, body, buttons,
 * in the middle of the screen's width. [top] is where the shape starts. The shape is grey: nothing here went well.
 */
@Composable
fun StateMessage(icon: Int, title: String, body: String, modifier: Modifier = Modifier, top: Int = 250, buttons: @Composable RowScope.() -> Unit = {}) {
    Column(modifier.padding(top = top.px).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(260.px).clip(MaterialShapes.Puffy.toShape()).background(XtraColors.ButtonOnSurface), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = XtraColors.ChipText, modifier = Modifier.size(108.px))
        }
        Text(title, style = XtraType.display(60), color = XtraColors.Text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 44.px).widthIn(max = 1600.px))
        if (body.isNotEmpty()) {
            Text(body, style = XtraType.body(28), color = XtraColors.Secondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.px).widthIn(max = 1300.px))
        }
        Row(Modifier.padding(top = 44.px), horizontalArrangement = Arrangement.spacedBy(16.px), content = buttons)
    }
}
