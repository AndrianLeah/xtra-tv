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

/** The app's own tones, Material's primary: buttons that are on, focused rows, tiles, what has been watched. */
val AccentTones: FocusTones = focusTones(XtraColors.Accent)

/** Material's tertiary: for a moment that stands out, as points earned. */
val HighlightTones: FocusTones = focusTones(XtraColors.Highlight)

/** [share] of the accent over a card, for a row or a bar behind text. */
fun accentOver(share: Float): Color = mix(XtraColors.Surface, XtraColors.Accent, share)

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
    val value = hex?.removePrefix("#")?.takeIf { it.length == 6 && it.uppercase() !in TwitchDefaults }?.toLongOrNull(16) ?: return XtraColors.Accent
    return Color(0xFF000000 or value)
}
