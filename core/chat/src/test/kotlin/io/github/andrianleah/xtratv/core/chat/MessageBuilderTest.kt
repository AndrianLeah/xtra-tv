package io.github.andrianleah.xtratv.core.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageBuilderTest {
    private val sourPls = Emote("SourPls", "bttv/SourPls", true, false, EmoteSource.Bttv)
    private val omegalul = Emote("OMEGALUL", "7tv/OMEGALUL", false, false, EmoteSource.SevenTv)
    private val rainTime = Emote("RainTime", "7tv/RainTime", true, true, EmoteSource.SevenTv)
    private val emotes = Emotes.of(channel = mapOf("OMEGALUL" to omegalul), global = mapOf("SourPls" to sourPls, "RainTime" to rainTime))

    private fun message(text: String, ranges: List<TwitchEmoteRange> = emptyList()) =
        ChatEvent.Message("id", "u", "U", null, emptyList(), text, ranges, false)

    @Test
    fun twitchRangesThenWords() {
        val parts = buildParts(message("Kappa hi SourPls", listOf(TwitchEmoteRange("25", 0, 4))), emotes)

        assertEquals(
            listOf(
                Part.EmoteImage(Emote("Kappa", "https://static-cdn.jtvnw.net/emoticons/v2/25/default/dark/2.0", false, false, EmoteSource.Twitch), emptyList()),
                Part.Text(" hi "),
                Part.EmoteImage(sourPls, emptyList()),
            ),
            parts,
        )
    }

    @Test
    fun zeroWidthStacksOnThePreviousEmote() {
        assertEquals(listOf(Part.EmoteImage(omegalul, listOf(rainTime))), buildParts(message("OMEGALUL RainTime"), emotes))
    }

    @Test
    fun zeroWidthAloneIsAnEmote() {
        assertEquals(listOf(Part.EmoteImage(rainTime, emptyList()), Part.Text(" hi")), buildParts(message("RainTime hi"), emotes))
        assertEquals(listOf(Part.Text("hi "), Part.EmoteImage(rainTime, emptyList())), buildParts(message("hi RainTime"), emotes))
    }
}
