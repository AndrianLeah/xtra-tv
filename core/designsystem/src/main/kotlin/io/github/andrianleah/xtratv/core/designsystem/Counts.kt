package io.github.andrianleah.xtratv.core.designsystem

import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource

/**
 * The quantity whose form a count written short ([formatViewers]) takes: below a thousand the count itself; 4.2K takes
 * a thousand's and 1.3M a million's ("de vues" in French), where the system's plural rules have one: Android 11's don't,
 * and there 1.3M reads like 4.2K ("vues").
 */
internal fun shortQuantity(count: Int): Int = when {
    count < 1_000 -> count
    count < FIRST_MILLION -> 1_000
    else -> 1_000_000
}

/** [plural] for [count], which its text holds written short: "1 viewer", "4.2K viewers". */
@Composable
fun countText(@PluralsRes plural: Int, count: Int): String =
    pluralStringResource(plural, shortQuantity(count), formatViewers(count, LocalConfiguration.current.locales[0]))
