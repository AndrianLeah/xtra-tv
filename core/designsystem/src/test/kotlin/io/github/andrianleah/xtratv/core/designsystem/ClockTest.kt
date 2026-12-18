package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClockTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun ticksOncePerSecond() {
        var calls = 0
        val seen = mutableListOf<Instant>()
        compose.setContent {
            val now by rememberTickingNow { calls += 1; Instant.ofEpochSecond(calls.toLong()) }
            seen += now
        }
        compose.waitForIdle()
        assertEquals(1, calls)

        compose.mainClock.advanceTimeBy(3_000)
        compose.waitForIdle()

        assertEquals(4, calls)
        assertEquals(Instant.ofEpochSecond(4), seen.last())
    }
}
