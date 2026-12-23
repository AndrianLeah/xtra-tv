package io.github.andrianleah.xtratv.core.designsystem

import java.text.NumberFormat
import java.util.Locale

/** A percentage as the language writes it: 62%, %62 in Turkish, 62 % in French. */
fun formatPercent(percent: Int, locale: Locale): String = NumberFormat.getPercentInstance(locale).format(percent / 100.0)
