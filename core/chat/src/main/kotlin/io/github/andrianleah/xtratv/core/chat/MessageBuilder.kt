package io.github.andrianleah.xtratv.core.chat

/** A piece of a chat line: text, or an emote with the zero-width emotes stacked on it. */
sealed interface Part {
    data class Text(val text: String) : Part
    data class EmoteImage(val emote: Emote, val overlays: List<Emote>) : Part
}

/**
 * Splits a message into text and emotes: Twitch's own ranges first (counted in code points), then each word
 * looked up in [emotes]. A zero-width emote right after an emote (one space between) stacks on it.
 */
fun buildParts(event: ChatEvent.Message, emotes: Emotes, sources: Set<EmoteSource> = AllEmoteSources): List<Part> =
    buildParts(event.text, event.twitchEmotes, emotes, sources)

/** [buildParts] for any text with Twitch's emote ranges: a message, or what a user wrote in a sub or announcement. */
fun buildParts(text: String, twitchEmotes: List<TwitchEmoteRange>, emotes: Emotes, sources: Set<EmoteSource> = AllEmoteSources): List<Part> {
    val parts = mutableListOf<Part>()
    fun addText(text: String) {
        if (text.isEmpty()) return
        val last = parts.lastOrNull()
        if (last is Part.Text) parts[parts.lastIndex] = Part.Text(last.text + text) else parts += Part.Text(text)
    }
    fun addEmote(emote: Emote) {
        if (emote.zeroWidth) {
            val last = parts.lastOrNull()
            val beforeLast = parts.getOrNull(parts.lastIndex - 1)
            if (last is Part.EmoteImage) {
                parts[parts.lastIndex] = last.copy(overlays = last.overlays + emote)
                return
            }
            if (last is Part.Text && last.text.isBlank() && beforeLast is Part.EmoteImage) {
                parts.removeAt(parts.lastIndex)
                parts[parts.lastIndex] = beforeLast.copy(overlays = beforeLast.overlays + emote)
                return
            }
        }
        parts += Part.EmoteImage(emote, emptyList())
    }
    fun addWords(text: String) = text.split(' ').forEachIndexed { index, word ->
        if (index > 0) addText(" ")
        val emote = if (word.isEmpty()) null else emotes.find(word, sources)
        if (emote != null) addEmote(emote) else addText(word)
    }

    val codePoints = text.codePoints().toArray()
    var at = 0
    // Twitch's own emotes are switched off with the rest: their words stay text.
    for (range in if (EmoteSource.Twitch in sources) twitchEmotes else emptyList()) {
        if (range.start < at || range.endInclusive >= codePoints.size || range.endInclusive < range.start) continue
        addWords(String(codePoints, at, range.start - at))
        val name = String(codePoints, range.start, range.endInclusive - range.start + 1)
        addEmote(Emote(name, "https://static-cdn.jtvnw.net/emoticons/v2/${range.id}/default/dark/2.0", false, false, EmoteSource.Twitch))
        at = range.endInclusive + 1
    }
    addWords(String(codePoints, at, codePoints.size - at))
    return parts
}
