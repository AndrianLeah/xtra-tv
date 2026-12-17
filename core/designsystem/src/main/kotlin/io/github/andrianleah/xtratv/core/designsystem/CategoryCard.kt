package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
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

/** Mockup component "Category card": box art 180×240 with the `large` corners, name, viewers; focus frames the art in the accent. */
@Composable
fun CategoryCard(category: Category, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val viewers = stringResource(R.string.designsystem_viewers, formatViewers(category.viewers, locale))
    CategoryCardFrame(category.displayName, viewers, onClick, modifier.testTag("category-${category.name}")) {
        if (category.boxArtUrl != null) {
            AsyncImage(category.boxArtUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Show all at the end of a row of [CategoryCard]s: the card with the chevron for box art, [label] ("Show all") for the name and [group] (the group's name) for the viewers. */
@Composable
fun CategoryCardShowAll(label: String, group: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    CategoryCardFrame(label, group, onClick, modifier) { ShowAllPicture() }
}

/** The card around its box [art]: the art's place, framed in the accent on focus, then [name] and [meta]. */
@Composable
private fun CategoryCardFrame(name: String, meta: String, onClick: () -> Unit, modifier: Modifier, art: @Composable BoxScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(
        modifier.width(XtraTheme.size.categoryWidth).clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardText),
    ) {
        Box(
            Modifier.size(XtraTheme.size.categoryWidth, XtraTheme.size.categoryHeight).clip(MaterialTheme.shapes.large).background(colors.surfaceContainerLow)
                .then(if (focused) Modifier.border(XtraTheme.size.focusRing, colors.primary, MaterialTheme.shapes.large) else Modifier),
            content = art,
        )
        Text(name, style = typography.labelMedium, color = if (focused) colors.onPrimaryContainer else colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(meta, style = typography.bodySmall, color = colors.outline, maxLines = 1)
    }
}
