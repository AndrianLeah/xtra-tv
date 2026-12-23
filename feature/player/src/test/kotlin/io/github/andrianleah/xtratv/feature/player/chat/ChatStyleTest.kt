package io.github.andrianleah.xtratv.feature.player.chat

import io.github.andrianleah.xtratv.core.chat.AllEmoteSources
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatStyleTest {
    /** Every option at a value that is not its default: one read into another's field shows here. */
    @Test
    fun eachOptionReachesItsOwnField() = runTest {
        val store = MemorySettingsStore()
        assertEquals(ChatStyle(), ChatStyle.from(store).first())
        with(ChatSettings) {
            store.set(position, ChatPosition.OverSolid)
            store.set(side, ChatSide.Left)
            store.set(width, ChatWidth.Wide)
            store.set(background, ChatBackground.Light)
            store.set(textSize, ChatTextSize.ExtraLarge)
            store.set(lineSpacing, LineSpacing.Compact)
            store.set(alternateRows, true)
            store.set(time, MessageTime.Seconds)
            store.set(badges, false)
            store.set(nameColours, NameColours.White)
            store.set(animatedEmotes, false)
            store.set(emoteSize, EmoteSize.Large)
            store.set(notices, false)
            store.set(deleted, DeletedMessages.Show)
            store.set(bots, false)
        }
        assertEquals(
            ChatStyle(
                position = ChatPosition.OverSolid, side = ChatSide.Left, width = ChatWidth.Wide, background = ChatBackground.Light,
                textSize = ChatTextSize.ExtraLarge, lineSpacing = LineSpacing.Compact, alternateRows = true, time = MessageTime.Seconds,
                badges = false, nameColours = NameColours.White, animatedEmotes = false, emoteSize = EmoteSize.Large, notices = false,
                deleted = DeletedMessages.Show, bots = false,
            ),
            ChatStyle.from(store).first(),
        )
    }

    /** A service added to the chat without its switch would draw emotes nobody can turn off. */
    @Test
    fun everyEmoteServiceHasItsSwitch() {
        assertEquals(EmoteSource.entries.toSet() - EmoteSource.Twitch, ChatSettings.emoteServices.keys)
        val rows = ChatSettings.section.items.filterIsInstance<SettingItem.Switch>().map { it.setting }
        assertEquals(ChatSettings.emoteServices.values.toList(), rows.filter { it in ChatSettings.emoteServices.values })
    }

    @Test
    fun aServiceSwitchedOffIsNotDrawn() = runTest {
        val store = MemorySettingsStore()
        val options = ChatOptions(store, backgroundScope)
        runCurrent()
        assertEquals(AllEmoteSources, options.emoteSources.value)
        ChatSettings.emoteServices.forEach { (service, switch) ->
            store.set(switch, false)
            runCurrent()
            assertEquals(AllEmoteSources - service, options.emoteSources.value)
            store.set(switch, true)
        }
        store.set(ChatSettings.emotes, false)
        runCurrent()
        assertEquals(emptySet<EmoteSource>(), options.emoteSources.value)
    }
}
