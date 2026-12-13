package io.github.andrianleah.xtratv.core.chat

data class IrcLine(val tags: Map<String, String>, val prefix: String?, val command: String, val params: List<String>, val trailing: String?)

/** Twitch's IRC lines (with the tags capability) into chat events. */
object IrcParser {
    fun parse(line: String): IrcLine? {
        var rest = line.trimEnd('\r', '\n')
        if (rest.isBlank()) return null
        val tags = if (rest.startsWith('@')) {
            val end = rest.indexOf(' ').takeIf { it > 0 } ?: return null
            rest.substring(1, end).split(';').associate { pair ->
                val eq = pair.indexOf('=')
                if (eq < 0) pair to "" else pair.substring(0, eq) to unescape(pair.substring(eq + 1))
            }.also { rest = rest.substring(end + 1) }
        } else emptyMap()
        val prefix = if (rest.startsWith(':')) {
            val end = rest.indexOf(' ').takeIf { it > 0 } ?: return null
            rest.substring(1, end).also { rest = rest.substring(end + 1) }
        } else null
        val trailingAt = rest.indexOf(" :")
        val trailing = if (trailingAt >= 0) rest.substring(trailingAt + 2) else null
        val head = (if (trailingAt >= 0) rest.substring(0, trailingAt) else rest).split(' ').filter { it.isNotEmpty() }
        val command = head.firstOrNull() ?: return null
        return IrcLine(tags, prefix, command, head.drop(1), trailing)
    }

    fun event(line: IrcLine): ChatEvent? = when (line.command) {
        "PRIVMSG" -> message(line)
        "USERNOTICE" -> ChatEvent.Notice(
            kind = when (line.tags["msg-id"]) {
                "sub" -> NoticeKind.Sub
                "resub" -> NoticeKind.Resub
                "subgift", "submysterygift" -> NoticeKind.Gift
                "raid" -> NoticeKind.Raid
                "announcement" -> NoticeKind.Announcement
                else -> NoticeKind.Other
            },
            systemText = line.tags["system-msg"].orEmpty(),
            userText = line.trailing?.takeIf { it.isNotBlank() },
            twitchEmotes = emoteRanges(line.tags["emotes"].orEmpty()),
            sentAt = sentAt(line),
        )
        "CLEARMSG" -> line.tags["target-msg-id"]?.let { ChatEvent.Deleted(it) }
        // Without a user it clears the whole chat; with one it is a ban or timeout, which a viewer does not need.
        "CLEARCHAT" -> if (line.trailing.isNullOrBlank()) ChatEvent.Cleared else null
        else -> null
    }

    private fun message(line: IrcLine): ChatEvent.Message? {
        val login = line.prefix?.substringBefore('!')?.takeIf { it.isNotEmpty() } ?: return null
        var text = line.trailing ?: return null
        val action = text.startsWith("\u0001ACTION ") && text.endsWith("\u0001")
        if (action) text = text.removePrefix("\u0001ACTION ").removeSuffix("\u0001")
        return ChatEvent.Message(
            id = line.tags["id"].orEmpty(),
            login = login,
            displayName = line.tags["display-name"]?.takeIf { it.isNotBlank() } ?: login,
            colorHex = line.tags["color"]?.takeIf { it.isNotBlank() },
            badges = line.tags["badges"].orEmpty().split(',').filter { '/' in it }.map { it.substringBefore('/') to it.substringAfter('/') },
            text = text,
            twitchEmotes = emoteRanges(line.tags["emotes"].orEmpty()),
            action = action,
            sentAt = sentAt(line),
        )
    }

    /** Twitch's own time for the message; without it, when it arrived. */
    private fun sentAt(line: IrcLine): Long = line.tags["tmi-sent-ts"]?.toLongOrNull() ?: System.currentTimeMillis()

    /** `25:0-4,12-16/1902:6-10`, sorted by position. */
    private fun emoteRanges(tag: String): List<TwitchEmoteRange> = tag.split('/').filter { ':' in it }.flatMap { group ->
        val id = group.substringBefore(':')
        group.substringAfter(':').split(',').mapNotNull { range ->
            val start = range.substringBefore('-').toIntOrNull() ?: return@mapNotNull null
            val end = range.substringAfter('-').toIntOrNull() ?: return@mapNotNull null
            TwitchEmoteRange(id, start, end)
        }
    }.sortedBy { it.start }

    /** IRCv3 tag escapes: `\s` space, `\:` semicolon, `\\` backslash; `\r` and `\n` are dropped. */
    private fun unescape(value: String): String {
        if ('\\' !in value) return value
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    's' -> out.append(' ')
                    ':' -> out.append(';')
                    '\\' -> out.append('\\')
                    'r', 'n' -> Unit
                    else -> out.append(value[i + 1])
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}
