package io.github.andrianleah.xtratv.feature.player.chat

import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.isKnownBot
import io.github.andrianleah.xtratv.core.settings.Setting
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** How the chat column is drawn and placed, from the chat options; one value, so the screen reads one flow, not fifteen. */
data class ChatStyle(
    val position: ChatPosition = ChatPosition.Beside,
    val side: ChatSide = ChatSide.Right,
    val width: ChatWidth = ChatWidth.Normal,
    val background: ChatBackground = ChatBackground.Dark,
    val textSize: ChatTextSize = ChatTextSize.Medium,
    val lineSpacing: LineSpacing = LineSpacing.Normal,
    val alternateRows: Boolean = false,
    val time: MessageTime = MessageTime.Off,
    val badges: Boolean = true,
    val nameColours: NameColours = NameColours.Theirs,
    val animatedEmotes: Boolean = true,
    val emoteSize: EmoteSize = EmoteSize.Medium,
    val notices: Boolean = true,
    val deleted: DeletedMessages = DeletedMessages.Hide,
    val bots: Boolean = true,
) {
    /** Whether [line] is drawn: notices, bots and deleted messages can each be left out. */
    fun shows(line: ChatLine): Boolean =
        (notices || line.notice == null) && (bots || !isKnownBot(line.login)) && (deleted == DeletedMessages.Show || !line.deleted)

    companion object {
        /** Each option beside the field it fills. */
        fun from(store: SettingsStore): Flow<ChatStyle> = with(ChatSettings) {
            combine(
                listOf(
                    store.into(position) { copy(position = it) },
                    store.into(side) { copy(side = it) },
                    store.into(width) { copy(width = it) },
                    store.into(background) { copy(background = it) },
                    store.into(textSize) { copy(textSize = it) },
                    store.into(lineSpacing) { copy(lineSpacing = it) },
                    store.into(alternateRows) { copy(alternateRows = it) },
                    store.into(time) { copy(time = it) },
                    store.into(badges) { copy(badges = it) },
                    store.into(nameColours) { copy(nameColours = it) },
                    store.into(animatedEmotes) { copy(animatedEmotes = it) },
                    store.into(emoteSize) { copy(emoteSize = it) },
                    store.into(notices) { copy(notices = it) },
                    store.into(deleted) { copy(deleted = it) },
                    store.into(bots) { copy(bots = it) },
                ),
            ) { fills -> fills.fold(ChatStyle()) { style, fill -> fill(style) } }
        }

        private fun <T> SettingsStore.into(setting: Setting<T>, fill: ChatStyle.(T) -> ChatStyle): Flow<(ChatStyle) -> ChatStyle> =
            flow(setting).map { value -> { style -> style.fill(value) } }
    }
}

/** Whether a line has the shaded row (`surface-container-low`): odd lines when rows alternate; [seq] counts lines, so a line keeps its colour as new ones arrive. */
fun shadedRow(seq: Long, alternate: Boolean): Boolean = alternate && seq % 2 == 1L
