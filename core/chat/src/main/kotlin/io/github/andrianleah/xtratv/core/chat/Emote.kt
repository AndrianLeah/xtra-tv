package io.github.andrianleah.xtratv.core.chat

enum class EmoteSource { Twitch, SevenTv, Bttv, Ffz }

/** An emote to draw at [url] (the 2x size); [zeroWidth] ones stack on the emote before them. */
data class Emote(val name: String, val url: String, val animated: Boolean, val zeroWidth: Boolean, val source: EmoteSource)
