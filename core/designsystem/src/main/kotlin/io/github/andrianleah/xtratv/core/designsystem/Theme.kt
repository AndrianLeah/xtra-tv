package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Scheme = darkColorScheme(
    primary = AccentTones.shape,
    onPrimary = AccentTones.onShape,
    primaryContainer = AccentTones.container,
    onPrimaryContainer = AccentTones.text,
    tertiary = HighlightTones.shape,
    onTertiary = HighlightTones.onShape,
    tertiaryContainer = HighlightTones.container,
    onTertiaryContainer = HighlightTones.text,
    background = XtraColors.Background,
    onBackground = XtraColors.Text,
    surface = XtraColors.Background,
    onSurface = XtraColors.Text,
    surfaceContainer = XtraColors.Surface,
    onSurfaceVariant = XtraColors.Secondary,
    outline = XtraColors.Divider,
)

/** OLED Material 3 Expressive: black background, expressive motion, colour only on what has focus. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun XtraTvTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(colorScheme = Scheme, motionScheme = MotionScheme.expressive(), content = content)
}
