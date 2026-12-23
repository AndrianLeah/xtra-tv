package io.github.andrianleah.xtratv.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalTime
import java.util.Locale

/** A time of day as the TV's clock setting writes it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClockTimeTest {
    private val evening = LocalTime.of(21, 5)

    /** The space before PM is a narrow one in the locale data. */
    private fun at(locale: Locale, use24Hour: Boolean) = clockFormatter(locale, use24Hour).format(evening).replace('\u202F', ' ')

    @Test
    fun followsTheSettingNotTheLanguage() {
        assertEquals("21:05", at(Locale.US, use24Hour = true))
        assertEquals("9:05 PM", at(Locale.US, use24Hour = false))
        assertEquals("21:05", at(Locale.ITALY, use24Hour = true))
    }
}
