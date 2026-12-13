package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.ui.graphics.Color
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.isKnownBot
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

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
        fun from(store: SettingsStore): Flow<ChatStyle> = with(ChatSettings) {
            combine(
                listOf<Flow<Any?>>(
                    store.flow(position), store.flow(side), store.flow(width), store.flow(background), store.flow(textSize), store.flow(lineSpacing), store.flow(alternateRows),
                    store.flow(time), store.flow(badges), store.flow(nameColours), store.flow(animatedEmotes), store.flow(emoteSize),
                    store.flow(notices), store.flow(deleted), store.flow(bots),
                ),
            ) { v ->
                ChatStyle(
                    v[0] as ChatPosition, v[1] as ChatSide, v[2] as ChatWidth, v[3] as ChatBackground, v[4] as ChatTextSize,
                    v[5] as LineSpacing, v[6] as Boolean, v[7] as MessageTime, v[8] as Boolean, v[9] as NameColours,
                    v[10] as Boolean, v[11] as EmoteSize, v[12] as Boolean, v[13] as DeletedMessages, v[14] as Boolean,
                )
            }
        }
    }
}

/** Odd lines get `#121214` when rows alternate; [seq] counts lines, so a line keeps its colour as new ones arrive. */
fun rowBackground(seq: Long, alternate: Boolean): Color = if (alternate && seq % 2 == 1L) Color(0xFF121214) else Color.Transparent
