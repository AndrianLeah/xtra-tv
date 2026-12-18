@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.annotation.DrawableRes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/**
 * A [StateMessage] with an [icon], [top] below what is above it (none for a message its caller centres), and an optional
 * [action] button ([onAction], with an [actionIcon], of [actionSize]). When [takeFocus] is true, as the message shows and
 * again whenever it turns true, the focus goes to the action, or, with none, to [fallbackFocus] (nothing below can take
 * it): the tab above, say.
 */
@Composable
fun FocusedMessage(
    title: String,
    @DrawableRes icon: Int,
    top: Dp = 0.dp,
    body: String = "",
    action: String? = null,
    onAction: () -> Unit = {},
    @DrawableRes actionIcon: Int? = null,
    actionSize: PillButtonSize = PillButtonSize.Large,
    takeFocus: Boolean = true,
    fallbackFocus: FocusRequester? = null,
) {
    val actionFocus = remember { FocusRequester() }
    StateMessage(
        title = title,
        body = body,
        modifier = Modifier.padding(top = top),
        content = { StateIcon(icon) },
        action = action?.let { text -> @Composable { PillButton(text, onAction, Modifier.focusRequester(actionFocus), icon = actionIcon, size = actionSize) } },
    )
    LaunchedEffect(takeFocus) { if (takeFocus) (if (action != null) actionFocus else fallbackFocus)?.requestFocus() }
}
