package io.github.andrianleah.xtratv.feature.player.chat

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.decode.BitmapFactoryDecoder
import coil3.request.ImageRequest
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.Emote
import io.github.andrianleah.xtratv.core.chat.FfzEffects
import io.github.andrianleah.xtratv.core.chat.Part
import io.github.andrianleah.xtratv.core.designsystem.EmoteEffects
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.designsystem.pxSp
import io.github.andrianleah.xtratv.feature.player.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Only the newest lines play animated emotes; older ones show the first frame (2 GB RAM). */
private const val ANIMATED_LINES = 25

/** The badge beside the text: 24 px at the default 22. */
private const val BADGE_PER_TEXT = 1.1f

/** Whether emotes on the line [lineFromNewest] lines up from the bottom move: never when switched off. */
internal fun emoteAnimates(switchedOn: Boolean, lineFromNewest: Int) = switchedOn && lineFromNewest < ANIMATED_LINES

/**
 * The chat column (mockups "Player · chat beside video", "… over video, see-through", "… over video, solid"),
 * newest line at the bottom, drawn as the chat options say ([style]). [lines] is read here: a busy chat has new ones seven
 * times a second, and only this column is drawn again. [taken]: the height a poll or prediction takes at
 * the top; the lines stay below it.
 */
@Composable
fun ChatPanel(lines: () -> List<ChatLine>, style: ChatStyle, modifier: Modifier = Modifier, taken: Dp? = null) {
    val colors = MaterialTheme.colorScheme
    val background = when (style.position) {
        ChatPosition.Beside -> colors.background
        ChatPosition.OverSeeThrough -> colors.background.copy(alpha = style.background.alpha)
        ChatPosition.OverSolid -> colors.surfaceContainerLow
    }
    val vertical = if (style.position == ChatPosition.Beside) XtraTheme.space.chatY else XtraTheme.space.chatYOver
    val half = style.lineSpacing.px.px / 2
    val all = lines()
    val shown = remember(all, style) { all.filter(style::shows) }
    val list = rememberLazyListState()
    // New lines go in before the first item of this reversed, keyed list, and a keyed list keeps its old first item
    // in view: without this the chat stops moving until that line is trimmed. Nobody scrolls chat, so always pin.
    if (shown.isNotEmpty()) list.requestScrollToItem(0)
    Box(modifier.width(style.width.px.px).fillMaxSize().background(background)) {
        LazyColumn(
            state = list,
            // Every row carries half the line spacing above and below it (so a shade can take it), and the list gives that
            // much back at its ends: the newest line stays where it was.
            modifier = Modifier.fillMaxSize().padding(top = maxOf(vertical, taken ?: vertical) - half, bottom = vertical - half).testTag("chat-lines"),
            reverseLayout = true,
            verticalArrangement = Arrangement.Bottom,
            userScrollEnabled = false,
        ) {
            val newestFirst = shown.asReversed()
            items(newestFirst.size, key = { newestFirst[it].id }) { index ->
                val line = newestFirst[index]
                val animate = emoteAnimates(style.animatedEmotes, index)
                if (line.notice != null) {
                    // A notice is never shaded: the half spacing around it stays plain, on purpose (its own container is the highlight).
                    Box(Modifier.fillMaxWidth().padding(horizontal = XtraTheme.space.chatX, vertical = half)) { NoticeLine(line, style, animate) }
                } else {
                    // A shaded row's colour spans the column, half the line spacing above and below the words; the words sit chatX in.
                    val shade = if (style.alternateRows && shadedRow(line.seq, true)) Modifier.background(colors.surfaceContainerLow) else Modifier
                    Box(Modifier.fillMaxWidth().testTag("chat-row").then(shade).padding(horizontal = XtraTheme.space.chatX, vertical = half)) {
                        MessageLine(line, style, animate)
                    }
                }
            }
        }
        // The hairline sits on the column's edge next to the video, over the lines: a shaded row reaches that edge.
        if (style.position == ChatPosition.Beside) {
            Box(Modifier.align(if (style.side == ChatSide.Left) Alignment.TopEnd else Alignment.TopStart).width(XtraTheme.size.hairline).fillMaxSize().background(colors.outlineVariant).testTag("chat-hairline"))
        }
    }
}

@Composable
private fun NoticeLine(line: ChatLine, style: ChatStyle, animate: Boolean) {
    val notice = line.notice ?: return
    val notices = XtraTheme.colors
    Column(
        Modifier.fillMaxWidth().testTag("chat-notice").background(notices.noticeContainer, MaterialTheme.shapes.medium).padding(horizontal = XtraTheme.space.noticeX, vertical = XtraTheme.space.noticeY),
        verticalArrangement = Arrangement.spacedBy(XtraTheme.space.cardLines),
    ) {
        if (notice.systemText.isNotBlank()) Text(notice.systemText, style = XtraTheme.type.chat(style.textSize.px).copy(fontWeight = FontWeight.Bold), color = notices.onNotice)
        if (line.parts.isNotEmpty()) {
            val text = remember(line.id, line.parts) { buildAnnotatedString { appendParts(line.parts, actionColor = null) } }
            Text(text, inlineContent = emoteContent(line.id, line.parts, animate, style.emoteSize.px), style = XtraTheme.type.chat(style.textSize.px - 2), color = notices.onNoticeVariant)
        }
    }
}

/** The time it was sent, if shown; badges, if shown; the name in its colour or white; then the text with emotes inline. */
@Composable
private fun MessageLine(line: ChatLine, style: ChatStyle, animate: Boolean) {
    val deletedLabel = stringResource(R.string.chat_message_deleted)
    val colors = MaterialTheme.colorScheme
    val quiet = colors.outline
    val nameColor = if (style.nameColours == NameColours.White) colors.onSurface else Color(line.nameColor)
    val text = remember(line, style.time, style.badges, nameColor, quiet, deletedLabel) {
        buildAnnotatedString {
            sentTime(line.sentAt, style.time)?.let { withStyle(SpanStyle(color = quiet)) { append(it); append(" ") } }
            if (style.badges) line.badges.forEachIndexed { i, _ -> appendInlineContent("badge$i", " "); append(" ") }
            withStyle(SpanStyle(color = nameColor, fontWeight = FontWeight.Bold)) { append(line.name) }
            append(" ")
            if (line.deleted) {
                withStyle(SpanStyle(color = quiet, fontStyle = FontStyle.Italic)) { append(deletedLabel) }
            } else {
                appendParts(line.parts, actionColor = if (line.action) nameColor else null)
            }
        }
    }
    // A badge is as tall as the text it sits in, a tenth more (24 at the default 22), so it follows the size the person chose.
    val badgePx = style.textSize.px * BADGE_PER_TEXT
    val badgeShape = MaterialTheme.shapes.extraSmall
    val badges = remember(line.id, style.badges, badgePx, badgeShape) {
        if (!style.badges) emptyMap() else line.badges.withIndex().associate { (i, url) ->
            "badge$i" to InlineTextContent(Placeholder(badgePx.pxSp, badgePx.pxSp, PlaceholderVerticalAlign.Center)) {
                AsyncImage(url, contentDescription = null, modifier = Modifier.testTag("chat-badge").fillMaxSize().clip(badgeShape))
            }
        }
    }
    val emotes = if (line.deleted) emptyMap() else emoteContent(line.id, line.parts, animate, style.emoteSize.px)
    Text(text, inlineContent = badges + emotes, style = XtraTheme.type.chat(style.textSize.px), color = colors.onSurface)
}

/** "14:05" or "14:05:32" in the TV's time zone, or null when message times are off. */
private fun sentTime(sentAt: Long, time: MessageTime): String? = when (time) {
    MessageTime.Off -> null
    MessageTime.Minutes -> TIME_MINUTES.format(Instant.ofEpochMilli(sentAt).atZone(ZoneId.systemDefault()))
    MessageTime.Seconds -> TIME_SECONDS.format(Instant.ofEpochMilli(sentAt).atZone(ZoneId.systemDefault()))
}

private val TIME_MINUTES = DateTimeFormatter.ofPattern("HH:mm")
private val TIME_SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss")

/** Text parts as they are (in [actionColor] for /me), emotes as inline slots named `emote<index>`; a modifier is never drawn alone. */
private fun AnnotatedString.Builder.appendParts(parts: List<Part>, actionColor: Color?) = parts.forEachIndexed { i, part ->
    when (part) {
        is Part.Text -> if (actionColor != null) withStyle(SpanStyle(color = actionColor)) { append(part.text) } else append(part.text)
        is Part.EmoteImage -> if (part.emote.modifierFlags == 0) appendInlineContent("emote$i", part.emote.name)
    }
}

/** The images for [appendParts]' emote slots, each with its zero-width emotes stacked on top and its modifiers' effects. */
@Composable
private fun emoteContent(key: String, parts: List<Part>, animate: Boolean, sizePx: Int): Map<String, InlineTextContent> = remember(key, parts, animate, sizePx) {
    parts.withIndex().filter { (it.value as? Part.EmoteImage)?.emote?.modifierFlags == 0 }.associate { (i, part) ->
        part as Part.EmoteImage
        val wide = part.effects and FfzEffects.WIDE != 0
        val widthPx = if (wide) sizePx * 2 else sizePx
        val flipX = part.effects and FfzEffects.FLIP_X != 0
        val flipY = part.effects and FfzEffects.FLIP_Y != 0
        // A graphics layer for the few flipped emotes only: most lines have none, and a layer per emote costs on the Shield.
        val flips = if (flipX || flipY) Modifier.graphicsLayer(scaleX = if (flipX) -1f else 1f, scaleY = if (flipY) -1f else 1f) else Modifier
        val filter = if (part.effects and FfzEffects.CURSED != 0) EmoteEffects.cursed else null
        "emote$i" to InlineTextContent(Placeholder(widthPx.pxSp, sizePx.pxSp, PlaceholderVerticalAlign.Center)) {
            Box(Modifier.fillMaxSize().then(flips), contentAlignment = Alignment.Center) {
                EmoteImage(part.emote, animate, wide, filter)
                part.overlays.forEach { EmoteImage(it, animate, wide, filter) }
            }
        }
    }
}

/**
 * The emote's picture. Older lines decode only the first frame of an animated one ([animate] off); that still picture has
 * its own place in the memory cache, or it would answer for the moving one too.
 */
internal fun emoteRequest(context: Context, emote: Emote, animate: Boolean): ImageRequest = ImageRequest.Builder(context).data(emote.url).apply {
    if (!animate && emote.animated) decoderFactory(BitmapFactoryDecoder.Factory()).memoryCacheKeyExtra("frames", "first")
}.build()

@Composable
private fun EmoteImage(emote: Emote, animate: Boolean, fill: Boolean, filter: ColorFilter?) {
    val context = LocalContext.current
    val request = remember(emote.url, animate) { emoteRequest(context, emote, animate) }
    AsyncImage(request, contentDescription = emote.name, contentScale = if (fill) ContentScale.FillBounds else ContentScale.Fit, colorFilter = filter, modifier = Modifier.fillMaxSize())
}
