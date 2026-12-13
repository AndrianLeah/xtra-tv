package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.request.ImageRequest
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.Emote
import io.github.andrianleah.xtratv.core.chat.Part
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.designsystem.pxSp

/** Only the newest lines play animated emotes; older ones show the first frame (2 GB RAM). */
private const val ANIMATED_LINES = 25

/** Whether emotes on the line [lineFromNewest] lines up from the bottom move: never when switched off. */
internal fun emoteAnimates(switchedOn: Boolean, lineFromNewest: Int) = switchedOn && lineFromNewest < ANIMATED_LINES

/**
 * The chat column (mockups "Player · chat beside video", "… over video, see-through", "… over video, solid"):
 * 480 px, newest line at the bottom, 16 px between lines.
 */
@Composable
fun ChatPanel(lines: List<ChatLine>, position: ChatPosition, modifier: Modifier = Modifier, animatedEmotes: Boolean = true) {
    val background = when (position) {
        ChatPosition.Beside -> Color.Black
        ChatPosition.OverSeeThrough -> Color.Black.copy(alpha = 0.78f)
        ChatPosition.OverSolid -> XtraColors.Toolbar
    }
    val vertical = if (position == ChatPosition.Beside) 40 else 48
    val list = rememberLazyListState()
    // New lines go in before the first item of this reversed, keyed list, and a keyed list keeps its old first item
    // in view: without this the chat stops moving until that line is trimmed. Nobody scrolls chat, so always pin.
    if (lines.isNotEmpty()) list.requestScrollToItem(0)
    Box(modifier.width(CHAT_WIDTH.px).fillMaxSize().background(background)) {
        if (position == ChatPosition.Beside) Box(Modifier.width(1.px).fillMaxSize().background(XtraColors.Divider))
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().padding(horizontal = 32.px, vertical = vertical.px),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(16.px, Alignment.Bottom),
            userScrollEnabled = false,
        ) {
            val newestFirst = lines.asReversed()
            items(newestFirst.size, key = { newestFirst[it].id }) { index ->
                val line = newestFirst[index]
                val animate = emoteAnimates(animatedEmotes, index)
                if (line.notice != null) NoticeLine(line, animate) else MessageLine(line, animate)
            }
        }
    }
}

@Composable
private fun NoticeLine(line: ChatLine, animate: Boolean) {
    val notice = line.notice ?: return
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF2A1A40), RoundedCornerShape(18.px)).padding(horizontal = 18.px, vertical = 14.px),
        verticalArrangement = Arrangement.spacedBy(4.px),
    ) {
        if (notice.systemText.isNotBlank()) Text(notice.systemText, style = XtraType.bold(22), color = Color(0xFFE6D6FF))
        if (line.parts.isNotEmpty()) {
            val text = remember(line.id) { buildAnnotatedString { appendParts(line.parts, actionColor = null) } }
            Text(text, inlineContent = emoteContent(line.id, line.parts, animate), style = XtraType.body(20), color = Color(0xFFB9A6D9))
        }
    }
}

/** Badges, the name in its colour, then text with emotes inline (overlays stacked on their emote). */
@Composable
private fun MessageLine(line: ChatLine, animate: Boolean) {
    val text = remember(line.id) {
        buildAnnotatedString {
            line.badges.forEachIndexed { i, _ -> appendInlineContent("badge$i", " "); append(" ") }
            withStyle(SpanStyle(color = Color(line.nameColor), fontWeight = FontWeight.Bold)) { append(line.name) }
            append(" ")
            appendParts(line.parts, actionColor = if (line.action) Color(line.nameColor) else null)
        }
    }
    val inline = remember(line.id) {
        line.badges.withIndex().associate { (i, url) ->
            "badge$i" to InlineTextContent(Placeholder(24.pxSp, 24.pxSp, PlaceholderVerticalAlign.Center)) {
                AsyncImage(url, contentDescription = null, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.px)))
            }
        }
    } + emoteContent(line.id, line.parts, animate)
    Text(text, inlineContent = inline, style = XtraType.body(22), color = Color(0xFFE4E4E8))
}

/** Text parts as they are (in [actionColor] for /me), emotes as inline slots named `emote<index>`. */
private fun AnnotatedString.Builder.appendParts(parts: List<Part>, actionColor: Color?) = parts.forEachIndexed { i, part ->
    when (part) {
        is Part.Text -> if (actionColor != null) withStyle(SpanStyle(color = actionColor)) { append(part.text) } else append(part.text)
        is Part.EmoteImage -> appendInlineContent("emote$i", part.emote.name)
    }
}

/** The images for [appendParts]' emote slots, each with its zero-width emotes stacked on top. */
@Composable
private fun emoteContent(key: String, parts: List<Part>, animate: Boolean): Map<String, InlineTextContent> = remember(key, animate) {
    parts.withIndex().filter { it.value is Part.EmoteImage }.associate { (i, part) ->
        part as Part.EmoteImage
        "emote$i" to InlineTextContent(Placeholder(32.pxSp, 32.pxSp, PlaceholderVerticalAlign.Center)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmoteImage(part.emote, animate)
                part.overlays.forEach { EmoteImage(it, animate) }
            }
        }
    }
}

@Composable
private fun EmoteImage(emote: Emote, animate: Boolean) {
    val context = LocalContext.current
    val request = remember(emote.url, animate) {
        ImageRequest.Builder(context).data(emote.url).apply {
            // Older lines decode only the first frame of an animated emote.
            if (!animate && emote.animated) decoderFactory(BitmapFactoryDecoder.Factory())
        }.build()
    }
    AsyncImage(request, contentDescription = emote.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
}
