package io.github.andrianleah.xtratv.core.chat

import kotlin.math.abs
import kotlin.math.pow

/** Twitch's colours for users who never chose one. */
private val DEFAULT_COLORS = longArrayOf(
    0xFF0000, 0x0000FF, 0x008000, 0xB22222, 0xFF7F50, 0x9ACD32, 0xFF4500, 0x2E8B57,
    0xDAA520, 0xD2691E, 0x5F9EA0, 0x1E90FF, 0xFF69B4, 0x8A2BE2, 0x00FF7F,
)

/**
 * The name colour as ARGB, readable on the black chat column: the user's colour (or Twitch's default for the login),
 * lightened toward white until its relative luminance reaches 0.2.
 */
fun readableNameColor(hex: String?, login: String): Long {
    var rgb = hex?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16)
        ?: DEFAULT_COLORS[abs(login.hashCode() % DEFAULT_COLORS.size)]
    var step = 0
    while (luminance(rgb) < 0.2 && step++ < 10) rgb = towardWhite(rgb, 0.15)
    return 0xFF000000L or rgb
}

private fun towardWhite(rgb: Long, fraction: Double): Long {
    fun channel(shift: Int): Long { val c = rgb shr shift and 0xFF; return (c + (255 - c) * fraction).toLong().coerceIn(0, 255) }
    return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun luminance(rgb: Long): Double {
    fun linear(c: Long): Double = (c / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    return 0.2126 * linear(rgb shr 16 and 0xFF) + 0.7152 * linear(rgb shr 8 and 0xFF) + 0.0722 * linear(rgb and 0xFF)
}
