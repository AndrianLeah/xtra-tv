package io.github.andrianleah.xtratv.core.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageBuilderTest {
    private val sourPls = Emote("SourPls", "bttv/SourPls", true, false, EmoteSource.Bttv)
    private val omegalul = Emote("OMEGALUL", "7tv/OMEGALUL", false, false, EmoteSource.SevenTv)
    private val rainTime = Emote("RainTime", "7tv/RainTime", true, true, EmoteSource.SevenTv)
    private fun modifier(name: String, flags: Int) = name to Emote(name, "ffz/$name", false, false, EmoteSource.Ffz, flags)
    private val emotes = Emotes.of(
        channel = mapOf("OMEGALUL" to omegalul),
        global = mapOf("SourPls" to sourPls, "RainTime" to rainTime, "Kappa" to Emote("Kappa", "twitch/Kappa", false, false, EmoteSource.Twitch)) +
            mapOf(
                modifier("ffzX", FfzEffects.HIDDEN or FfzEffects.FLIP_X),
                modifier("ffzW", FfzEffects.HIDDEN or FfzEffects.WIDE),
                modifier("ffzY", FfzEffects.HIDDEN or FfzEffects.FLIP_Y),
            ),
    )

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

    private val kappa = Emote("Kappa", "twitch/Kappa", false, false, EmoteSource.Twitch)

    @Test
    fun aModifierChangesTheEmoteBeforeIt() {
        assertEquals(listOf(Part.EmoteImage(kappa, emptyList(), FfzEffects.FLIP_X)), buildParts(message("Kappa ffzX"), emotes))
    }

    @Test
    fun twoModifiersAddUp() {
        assertEquals(
            listOf(Part.EmoteImage(kappa, emptyList(), FfzEffects.FLIP_X or FfzEffects.WIDE)),
            buildParts(message("Kappa ffzX ffzW"), emotes),
        )
    }

    @Test
    fun aModifierWithNoEmoteBeforeItIsDropped() {
        assertEquals(listOf(Part.Text("hello")), buildParts(message("ffzX hello"), emotes))
    }

    @Test
    fun aModifierAfterAZeroWidthStackChangesTheBaseEmote() {
        assertEquals(
            listOf(Part.EmoteImage(omegalul, listOf(rainTime), FfzEffects.FLIP_Y)),
            buildParts(message("OMEGALUL RainTime ffzY"), emotes),
        )
    }

    @Test
    fun aModifierAfterTextIsDropped() {
        assertEquals(listOf(Part.Text("hi")), buildParts(message("hi ffzY"), emotes))
    }
}
