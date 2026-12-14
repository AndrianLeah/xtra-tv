package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Mockup component "Button"'s Size: Regular in dialogs and panels; Compact where a row has less room (the live bar). */
enum class PillButtonSize(internal val height: Int, internal val padding: Int, internal val label: Int) {
    Regular(height = 76, padding = 44, label = 26),
    Compact(height = 48, padding = 28, label = 22),
}

/** A rounded text button (mockup "New code", "Try again"): light when focused, dark otherwise. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unfocusedColor: Color = XtraColors.Toolbar,
    size: PillButtonSize = PillButtonSize.Regular,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier
            .height(size.height.px)
            .background(if (focused) XtraColors.Text else unfocusedColor, RoundedCornerShape((size.height / 2).px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = size.padding.px),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = XtraType.label(size.label), color = if (focused) XtraColors.OnLight else XtraColors.Text, maxLines = 1)
    }
}
