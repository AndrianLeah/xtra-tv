package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import java.time.Instant

/** The time now, as it was when first composed and again every second after; convert it for milliseconds (`toEpochMilli()`) or seconds (`epochSecond`). */
@Composable
fun rememberTickingNow(): State<Instant> = rememberTickingNow(Instant::now)

/** [rememberTickingNow] with its own [clock]. */
@Composable
internal fun rememberTickingNow(clock: () -> Instant): State<Instant> {
    val now = remember { mutableStateOf(clock()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now.value = clock() } }
    return now
}
