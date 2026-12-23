package io.github.andrianleah.xtratv.feature.player.chat

import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.SwitchSetting
import io.github.andrianleah.xtratv.core.settings.enumChoice
import io.github.andrianleah.xtratv.feature.player.R

enum class ChatPosition { Beside, OverSeeThrough, OverSolid }

enum class ChatSide { Right, Left }

enum class ChatWidth(val px: Int) { Narrow(384), Normal(480), Wide(576) }

/** How dark the column is over the video when see-through. */
enum class ChatBackground(val alpha: Float) { Light(0.5f), Medium(0.65f), Dark(0.8f) }

enum class ChatTextSize(val px: Int) { Small(20), Medium(22), Large(26), ExtraLarge(30) }

enum class LineSpacing(val px: Int) { Compact(8), Normal(16), Relaxed(24) }

enum class MessageTime { Off, Minutes, Seconds }

enum class NameColours { Theirs, White }

enum class EmoteSize(val px: Int) { Small(28), Medium(40), Large(56) }

enum class DeletedMessages { Hide, Show }

/**
 * The chat options Andrian approved on 2026-12-13, saved under keys that must never be renamed. The same section
 * shows in Settings and in the player's Chat panel.
 */
object ChatSettings {
    val shown = SwitchSetting("chat.shown", R.string.chat_shown, true)
    val position = enumChoice("chat.position", R.string.chat_position, ChatPosition.Beside) {
        when (it) {
            ChatPosition.Beside -> R.string.player_chat_beside
            ChatPosition.OverSeeThrough -> R.string.player_chat_over_see_through
            ChatPosition.OverSolid -> R.string.player_chat_over_solid
        }
    }
    val side = enumChoice("chat.side", R.string.chat_side, ChatSide.Right) {
        when (it) { ChatSide.Right -> R.string.chat_side_right; ChatSide.Left -> R.string.chat_side_left }
    }
    val width = enumChoice("chat.width", R.string.chat_width, ChatWidth.Normal) {
        when (it) { ChatWidth.Narrow -> R.string.chat_width_narrow; ChatWidth.Normal -> R.string.chat_width_normal; ChatWidth.Wide -> R.string.chat_width_wide }
    }
    val background = enumChoice("chat.background", R.string.chat_background, ChatBackground.Dark) {
        when (it) { ChatBackground.Light -> R.string.chat_light; ChatBackground.Medium -> R.string.chat_medium; ChatBackground.Dark -> R.string.chat_dark }
    }
    val textSize = enumChoice("chat.textSize", R.string.chat_text_size, ChatTextSize.Medium) {
        when (it) {
            ChatTextSize.Small -> R.string.chat_size_small
            ChatTextSize.Medium -> R.string.chat_size_medium
            ChatTextSize.Large -> R.string.chat_size_large
            ChatTextSize.ExtraLarge -> R.string.chat_size_extra_large
        }
    }
    val lineSpacing = enumChoice("chat.lineSpacing", R.string.chat_line_spacing, LineSpacing.Normal) {
        when (it) { LineSpacing.Compact -> R.string.chat_spacing_compact; LineSpacing.Normal -> R.string.chat_spacing_normal; LineSpacing.Relaxed -> R.string.chat_spacing_relaxed }
    }
    val alternateRows = SwitchSetting("chat.alternateRows", R.string.chat_alternate_rows, false)
    val time = enumChoice("chat.time", R.string.chat_time, MessageTime.Off) {
        when (it) { MessageTime.Off -> R.string.chat_time_off; MessageTime.Minutes -> R.string.chat_time_minutes; MessageTime.Seconds -> R.string.chat_time_seconds }
    }
    val badges = SwitchSetting("chat.badges", R.string.chat_badges, true)
    val nameColours = enumChoice("chat.nameColours", R.string.chat_name_colours, NameColours.Theirs) {
        when (it) { NameColours.Theirs -> R.string.chat_names_theirs; NameColours.White -> R.string.chat_names_white }
    }
    val emotes = SwitchSetting("chat.emotes", R.string.chat_emotes, true)
    val animatedEmotes = SwitchSetting("chat.animatedEmotes", R.string.player_chat_animated_emotes, true)
    val emoteSize = enumChoice("chat.emoteSize", R.string.chat_emote_size, EmoteSize.Medium) {
        when (it) { EmoteSize.Small -> R.string.chat_emote_small; EmoteSize.Medium -> R.string.chat_emote_medium; EmoteSize.Large -> R.string.chat_emote_large }
    }
    val bttv = SwitchSetting("chat.bttv", R.string.chat_bttv, true)
    val sevenTv = SwitchSetting("chat.7tv", R.string.chat_7tv, true)
    val ffz = SwitchSetting("chat.ffz", R.string.chat_ffz, true)

    /** Each third-party emote service's switch, in the order of their rows. */
    val emoteServices: Map<EmoteSource, SwitchSetting> = mapOf(EmoteSource.Bttv to bttv, EmoteSource.SevenTv to sevenTv, EmoteSource.Ffz to ffz)
    val notices = SwitchSetting("chat.notices", R.string.chat_notices, true)
    val deleted = enumChoice("chat.deleted", R.string.chat_deleted, DeletedMessages.Hide) {
        when (it) { DeletedMessages.Hide -> R.string.chat_deleted_hide; DeletedMessages.Show -> R.string.chat_deleted_show }
    }
    val bots = SwitchSetting("chat.bots", R.string.chat_bots, true)

    val section = SettingsSection(
        id = "chat",
        title = R.string.player_chat,
        icon = DesignR.drawable.ic_chat,
        order = 2,
        items = listOf(
            SettingItem.Heading(R.string.chat_group_layout),
            SettingItem.Switch(shown), SettingItem.Choice(position), SettingItem.Choice(side), SettingItem.Choice(width), SettingItem.Choice(background),
            SettingItem.Heading(R.string.chat_group_messages),
            SettingItem.Choice(textSize), SettingItem.Choice(lineSpacing), SettingItem.Switch(alternateRows), SettingItem.Choice(time),
            SettingItem.Switch(badges), SettingItem.Choice(nameColours), SettingItem.Switch(notices), SettingItem.Choice(deleted), SettingItem.Switch(bots),
            SettingItem.Heading(R.string.chat_group_emotes),
            SettingItem.Switch(emotes), SettingItem.Switch(animatedEmotes), SettingItem.Choice(emoteSize),
        ) + emoteServices.values.map(SettingItem::Switch),
    )
}
