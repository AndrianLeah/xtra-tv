package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import io.github.andrianleah.xtratv.core.model.Category

/** Mockup component "Category card": box art 180×240 with radius 24, name, viewers; focus frames the art in purple. */
@Composable
fun CategoryCard(category: Category, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val locale = LocalConfiguration.current.locales[0]
    val purple = focusTones(XtraColors.TwitchPurple)
    Column(
        modifier.width(180.px).testTag("category-${category.name}").clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(14.px),
    ) {
        Box(Modifier.size(180.px, 240.px).clip(RoundedCornerShape(24.px)).background(if (focused) purple.shape else XtraColors.Surface)) {
            if (category.boxArtUrl != null) {
                AsyncImage(
                    category.boxArtUrl, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().padding(if (focused) 6.px else 0.px).clip(RoundedCornerShape(20.px)),
                )
            }
        }
        Text(category.displayName, style = XtraType.label(22), color = if (focused) purple.text else XtraColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(stringResource(R.string.designsystem_viewers, formatViewers(category.viewers, locale)), style = XtraType.body(20), color = XtraColors.Tertiary, maxLines = 1)
    }
}
