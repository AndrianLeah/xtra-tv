@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign

/**
 * The one message for every empty, failed and waiting state (mockup "Following — can't reach Twitch"): a 260 [shape]
 * holding [content] (an icon, or the loading indicator), the [title], the [body] and an optional [action], in the middle
 * of the width. The shape is grey: nothing here went well.
 */
@Composable
fun StateMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialShapes.Puffy.toShape(),
    content: @Composable BoxScope.() -> Unit,
    action: @Composable (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.testTag("state-message").size(XtraTheme.size.shapeState).clip(shape).background(colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
            content = content,
        )
        Text(
            title,
            style = MaterialTheme.typography.displayMedium,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = XtraTheme.space.stateTitle).widthIn(max = XtraTheme.size.messageTitle),
        )
        if (body.isNotEmpty()) {
            Text(
                body,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = XtraTheme.space.stateBody).widthIn(max = XtraTheme.size.messageBody),
            )
        }
        if (action != null) Box(Modifier.padding(top = XtraTheme.space.stateActions)) { action() }
    }
}

/** The icon a message's shape holds: `icon/state` big, in the colour of the shape's label. */
@Composable
fun StateIcon(icon: Int) {
    Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(XtraTheme.size.iconState))
}

/** What the screens call until they move to the one above: an icon in the shape, [top] where the shape starts, [buttons] in a row. */
@Composable
fun StateMessage(icon: Int, title: String, body: String, modifier: Modifier = Modifier, top: Int = 250, buttons: @Composable RowScope.() -> Unit = {}) {
    StateMessage(
        title,
        body,
        modifier.padding(top = top.px),
        content = {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(XtraTheme.size.iconState))
        },
        action = { Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel), content = buttons) },
    )
}
