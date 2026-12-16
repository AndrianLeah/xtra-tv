package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The colours a focused item takes from a streamer's (or the app's) brand colour, as the launcher does. */
data class FocusTones(val container: Color, val shape: Color, val onShape: Color, val text: Color)

fun focusTones(brand: Color): FocusTones = FocusTones(
    container = mix(brand, MixBase, 0.84f),
    shape = visibleShape(brand),
    onShape = mix(brand, Color.Black, 0.82f),
    text = mix(brand, Color.White, 0.88f),
)

/** What the container is mixed with: the surface every approved tone was made on. */
private val MixBase = Color(0xFF121214)

/** surface-container-low, the ground the shape has to stand out from. */
private val ShapeGround = Color(0xFF141416)

/** mix(brand, white, 0.25), lifted further toward white while a near-black brand would leave the shape under 3:1 on the ground. */
private fun visibleShape(brand: Color): Color {
    var share = 0.25f
    var shape = mix(brand, Color.White, share)
    while (contrast(shape, ShapeGround) < 3f && share < 1f) {
        share = minOf(1f, share + 0.01f)
        shape = mix(brand, Color.White, share)
    }
    return shape
}

private fun contrast(a: Color, b: Color): Float {
    val hi = maxOf(a.luminance(), b.luminance())
    val lo = minOf(a.luminance(), b.luminance())
    return (hi + 0.05f) / (lo + 0.05f)
}

/** The app's own tones, Material's primary: buttons that are on, focused rows, tiles, what has been watched. */
val AccentTones: FocusTones = focusTones(XtraTheme.palette.primaryKey)

/** Material's tertiary: for a moment that stands out, as points earned. */
val HighlightTones: FocusTones = focusTones(XtraTheme.palette.tertiaryKey)

/** [share] of the accent over a card, for a row or a bar behind text. */
fun accentOver(share: Float): Color = mix(MixBase, XtraTheme.palette.primaryKey, share)

/** Channel by channel in sRGB, as the mockups mix (Compose's `lerp` works in Oklab and gives other tones). */
private fun mix(from: Color, to: Color, fraction: Float) = Color(
    red = from.red + (to.red - from.red) * fraction,
    green = from.green + (to.green - from.green) * fraction,
    blue = from.blue + (to.blue - from.blue) * fraction,
)

/** Twitch gives its own purple to a streamer who has chosen no colour. */
private val TwitchDefaults = setOf("9146FF", "9147FF")

/** A streamer's `RRGGBB` colour; the app's accent when they chose none or it does not parse. */
fun brandColor(hex: String?): Color {
    val value = hex?.removePrefix("#")?.takeIf { it.length == 6 && it.uppercase() !in TwitchDefaults }?.toLongOrNull(16) ?: return XtraTheme.palette.primaryKey
    return Color(0xFF000000 or value)
}
