package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.graphics.shapes.RoundedPolygon

/** What to do on the phone, first and then: each step's number on a shape of its own (mockups "Sign in" and "Report"). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Steps(first: String, second: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(XtraTheme.space.stepsGap)) {
        Step(MaterialShapes.Cookie4Sided, "1", first)
        Step(MaterialShapes.Clover4Leaf, "2", second)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Step(shape: RoundedPolygon, number: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.stepLabel), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(XtraTheme.size.pictureSmall).clip(shape.toShape()).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
            Text(number, style = XtraTheme.type.initial(XtraTheme.size.pictureSmall), color = colors.onPrimaryContainer)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
    }
}
