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

/** A rounded text button (mockup "New code", "Try again"): light when focused, dark otherwise. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, unfocusedColor: Color = XtraColors.Toolbar) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier
            .height(76.px)
            .background(if (focused) XtraColors.Text else unfocusedColor, RoundedCornerShape(38.px))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 44.px),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = XtraType.label(26), color = if (focused) XtraColors.OnLight else XtraColors.Text, maxLines = 1)
    }
}
