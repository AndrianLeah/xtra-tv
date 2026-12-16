package io.github.andrianleah.xtratv.feature.signin

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter

/** The QR code of [text], [sizePx] modules square (0 gives the code's own module count), with no quiet zone. */
fun qrMatrix(text: String, sizePx: Int): BitMatrix =
    QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, mapOf(EncodeHintType.MARGIN to 0))

/** Draws [text] as a QR code filling [modifier]'s square. */
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.background) {
    val matrix = remember(text) { qrMatrix(text, 0) }
    Canvas(modifier) {
        val cell = size.minDimension / matrix.width
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix[x, y]) drawRect(color, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}
