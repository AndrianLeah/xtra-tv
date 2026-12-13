package io.github.andrianleah.xtratv.feature.player.chat

import io.github.andrianleah.xtratv.core.chat.AllEmoteSources
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The chat options as the live and the VOD player read them: where the chat goes, how it looks, which emotes it draws. */
internal class ChatOptions(settings: SettingsStore, scope: CoroutineScope) {
    val position: StateFlow<ChatPosition> = settings.flow(ChatSettings.position).stateIn(scope, SharingStarted.Eagerly, ChatSettings.position.default)
    val shown: StateFlow<Boolean> = settings.flow(ChatSettings.shown).stateIn(scope, SharingStarted.Eagerly, ChatSettings.shown.default)
    val style: StateFlow<ChatStyle> = ChatStyle.from(settings).stateIn(scope, SharingStarted.Eagerly, ChatStyle())

    /** The emote services the chat draws: none with Emotes off, else Twitch's own plus each service switched on. */
    val emoteSources: StateFlow<Set<EmoteSource>> = combine(
        settings.flow(ChatSettings.emotes), settings.flow(ChatSettings.sevenTv), settings.flow(ChatSettings.bttv), settings.flow(ChatSettings.ffz),
    ) { emotes, sevenTv, bttv, ffz ->
        if (!emotes) emptySet() else buildSet {
            add(EmoteSource.Twitch)
            if (sevenTv) add(EmoteSource.SevenTv)
            if (bttv) add(EmoteSource.Bttv)
            if (ffz) add(EmoteSource.Ffz)
        }
    }.stateIn(scope, SharingStarted.Eagerly, AllEmoteSources)
}
