package io.github.andrianleah.xtratv.feature.player.chat

import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ChatPosition { Beside, OverSeeThrough, OverSolid }

/** Where the chat goes and whether emotes move, for the whole app. In memory until Plan 4 moves it to Settings. */
@Singleton
class ChatPrefs @Inject constructor() {
    val position = MutableStateFlow(ChatPosition.Beside)
    val shown = MutableStateFlow(true)

    /** Off shows every emote as a still image, for TVs slower than a Shield. */
    val animatedEmotes = MutableStateFlow(true)
}
