package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.graphics.Color

/** The colours a focused item takes from a streamer's (or the app's) brand colour, as the launcher does. */
data class FocusTones(val container: Color, val shape: Color, val onShape: Color, val text: Color)

fun focusTones(brand: Color): FocusTones = FocusTones(
    container = mix(brand, XtraColors.Surface, 0.84f),
    shape = mix(brand, Color.White, 0.25f),
    onShape = mix(brand, Color.Black, 0.82f),
    text = mix(brand, Color.White, 0.88f),
)

/** Channel by channel in sRGB, as the mockups mix (Compose's `lerp` works in Oklab and gives other tones). */
private fun mix(from: Color, to: Color, fraction: Float) = Color(
    red = from.red + (to.red - from.red) * fraction,
    green = from.green + (to.green - from.green) * fraction,
    blue = from.blue + (to.blue - from.blue) * fraction,
)

/** A streamer's `RRGGBB` colour; Twitch purple when there is none or it does not parse. */
fun brandColor(hex: String?): Color {
    val value = hex?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16) ?: return XtraColors.TwitchPurple
    return Color(0xFF000000 or value)
}
