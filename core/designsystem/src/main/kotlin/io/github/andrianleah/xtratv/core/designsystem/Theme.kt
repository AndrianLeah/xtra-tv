package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** md.sys.color (dark): every role of docs/design-system.md. The accent's and the highlight's come from their key through `focusTones`. */
val XtraColorScheme = darkColorScheme(
    primary = AccentTones.shape,
    onPrimary = AccentTones.onShape,
    primaryContainer = AccentTones.container,
    onPrimaryContainer = AccentTones.text,
    inversePrimary = XtraTheme.palette.primaryKey,
    secondary = Color(0xFFC8C8D0),
    onSecondary = Color(0xFF111113),
    secondaryContainer = Color(0xFF26262A),
    onSecondaryContainer = Color(0xFFC8C8D0),
    tertiary = HighlightTones.shape,
    onTertiary = HighlightTones.onShape,
    tertiaryContainer = HighlightTones.container,
    onTertiaryContainer = HighlightTones.text,
    error = Color(0xFFFF5A6E),
    onError = Color(0xFF111113),
    errorContainer = Color(0xFF3B171E),
    onErrorContainer = Color(0xFFFFE9EC),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEDEDF0),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF3A3A40),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = Color(0xFF1C1C20),
    surfaceContainerHigh = Color(0xFF26262A),
    surfaceContainerHighest = Color(0xFF2E2E33),
    surfaceVariant = Color(0xFF1C1C20),
    onSurface = Color(0xFFEDEDF0),
    onSurfaceVariant = Color(0xFF8E8E96),
    outline = Color(0xFF6E6E76),
    outlineVariant = Color(0xFF1C1C20),
    inverseSurface = Color(0xFFEDEDF0),
    inverseOnSurface = Color(0xFF111113),
    scrim = Color(0xD9000000),
    surfaceTint = AccentTones.shape,
)

private fun role(family: FontFamily, weight: FontWeight, sizePx: Int, linePx: Int, trackingPx: Float = 0f) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = sizePx.pxSp,
    lineHeight = linePx.pxSp,
    letterSpacing = trackingPx.pxSp,
    lineHeightStyle = Tight,
)

/** md.sys.typescale: the 15 roles. Display and headline are Bricolage and tracked; title, body and label are Rethink. */
val XtraTypography = Typography(
    displayLarge = role(Bricolage, FontWeight.Bold, 84, 100, -2f),
    displayMedium = role(Bricolage, FontWeight.Bold, 64, 76, -1.5f),
    displaySmall = role(Bricolage, FontWeight.Bold, 56, 68, -1.2f),
    headlineLarge = role(Bricolage, FontWeight.Bold, 48, 58, -1f),
    headlineMedium = role(Bricolage, FontWeight.Bold, 44, 52, -1f),
    headlineSmall = role(Bricolage, FontWeight.Bold, 36, 44, -0.8f),
    titleLarge = role(Rethink, FontWeight.SemiBold, 34, 44),
    titleMedium = role(Rethink, FontWeight.SemiBold, 28, 36),
    titleSmall = role(Rethink, FontWeight.SemiBold, 24, 32),
    bodyLarge = role(Rethink, FontWeight.Medium, 28, 36),
    bodyMedium = role(Rethink, FontWeight.Medium, 24, 32),
    bodySmall = role(Rethink, FontWeight.Medium, 20, 26),
    labelLarge = role(Rethink, FontWeight.SemiBold, 24, 32),
    labelMedium = role(Rethink, FontWeight.SemiBold, 20, 26),
    labelSmall = role(Rethink, FontWeight.SemiBold, 18, 24),
)

/** md.sys.shape.corner; `none` is RectangleShape and `full` is CircleShape, which Material has no slot for. */
val XtraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.px),
    small = RoundedCornerShape(12.px),
    medium = RoundedCornerShape(16.px),
    large = RoundedCornerShape(24.px),
    largeIncreased = RoundedCornerShape(32.px),
    extraLarge = RoundedCornerShape(40.px),
    extraLargeIncreased = RoundedCornerShape(48.px),
    extraExtraLarge = RoundedCornerShape(64.px),
)

/** OLED Material 3 Expressive: black background, expressive motion, colour only on what has focus. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun XtraTvTheme(content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = XtraColorScheme,
        typography = XtraTypography,
        shapes = XtraShapes,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
