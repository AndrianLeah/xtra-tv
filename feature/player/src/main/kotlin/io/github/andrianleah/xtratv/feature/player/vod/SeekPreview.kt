package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import coil3.toBitmap
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Storyboard
import kotlin.math.roundToInt

/** One storyboard frame: the sheet it is on, and its cell. */
data class StoryboardFrame(val image: String, val col: Int, val row: Int)

/** The frame shown for [seconds] into the video; past the end, the last one. */
fun Storyboard.frameAt(seconds: Long): StoryboardFrame? {
    if (images.isEmpty() || intervalSeconds <= 0 || cols <= 0 || rows <= 0) return null
    val perSheet = cols * rows
    val last = minOf(maxOf(count, 1), images.size * perSheet) - 1
    val index = (seconds / intervalSeconds).coerceIn(0, last.toLong()).toInt()
    val cell = index % perSheet
    return StoryboardFrame(images[index / perSheet], col = cell % cols, row = cell / cols)
}

/** The storyboard frame at [targetMs] (mockup "VOD · seeking": 320×180, radius 16, a light frame), over the seek bar. */
@Composable
internal fun SeekPreview(storyboard: Storyboard, targetMs: Long, modifier: Modifier = Modifier) {
    val frame = storyboard.frameAt(targetMs / 1_000) ?: return
    val context = LocalContext.current
    // One sheet at a time (about 1100×1240 px): the next sheet replaces it as the target moves on.
    val sheet by produceState<ImageBitmap?>(null, frame.image) {
        val request = ImageRequest.Builder(context).data(frame.image).size(Size.ORIGINAL).build()
        value = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
    }
    val shape = RoundedCornerShape(16.px)
    Box(modifier.size(320.px, 180.px).clip(shape).background(XtraColors.Surface).border(3.px, XtraColors.Text, shape)) {
        val image = sheet ?: return@Box
        Canvas(Modifier.fillMaxSize()) {
            drawImage(
                image,
                srcOffset = IntOffset(frame.col * storyboard.width, frame.row * storyboard.height),
                srcSize = IntSize(storyboard.width, storyboard.height),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            )
        }
    }
}
