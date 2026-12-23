package io.github.andrianleah.xtratv.feature.player.chat

import io.github.andrianleah.xtratv.core.chat.AllEmoteSources
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The chat options as the live and the VOD player read them: whether it shows, where it goes and how it looks, which emotes it draws. */
internal class ChatOptions(settings: SettingsStore, scope: CoroutineScope) {
    val shown: StateFlow<Boolean> = settings.flow(ChatSettings.shown).stateIn(scope, SharingStarted.Eagerly, ChatSettings.shown.default)
    val style: StateFlow<ChatStyle> = ChatStyle.from(settings).stateIn(scope, SharingStarted.Eagerly, ChatStyle())

    /** The emote services the chat draws: none with Emotes off, else Twitch's own plus each service switched on. */
    val emoteSources: StateFlow<Set<EmoteSource>> = combine(
        settings.flow(ChatSettings.emotes),
        combine(ChatSettings.emoteServices.map { (service, switch) -> settings.flow(switch).map { on -> service.takeIf { on } } }) { it.filterNotNull() },
    ) { emotes, services -> if (emotes) services.toSet() + EmoteSource.Twitch else emptySet() }
        .stateIn(scope, SharingStarted.Eagerly, AllEmoteSources)
}
