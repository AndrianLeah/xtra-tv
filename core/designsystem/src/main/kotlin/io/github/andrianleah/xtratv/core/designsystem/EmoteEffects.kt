package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

/** xtra.effect: what FrankerFaceZ's modifier emotes do to a picture that a layer transform cannot. */
object EmoteEffects {
    /** `xtra.effect.cursed`: grey (saturation 0), then contrast 1.75, as FrankerFaceZ's ffzCursed. */
    val cursed: ColorFilter = ColorFilter.colorMatrix(
        ColorMatrix().apply {
            setToSaturation(0f)
            timesAssign(
                ColorMatrix(
                    floatArrayOf(
                        1.75f, 0f, 0f, 0f, -191.25f,
                        0f, 1.75f, 0f, 0f, -191.25f,
                        0f, 0f, 1.75f, 0f, -191.25f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        },
    )
}
