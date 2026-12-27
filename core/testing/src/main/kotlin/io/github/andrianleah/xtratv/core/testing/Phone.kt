package io.github.andrianleah.xtratv.core.testing

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** What a phone reads in [picture]: the text of the code drawn there. It throws where there is none. */
fun scan(picture: ImageBitmap): String {
    val map = picture.toPixelMap()
    val pixels = IntArray(map.width * map.height) { map[it % map.width, it / map.width].toArgb() }
    return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(map.width, map.height, pixels)))).text
}
