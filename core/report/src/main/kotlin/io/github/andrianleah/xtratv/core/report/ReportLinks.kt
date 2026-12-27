package io.github.andrianleah.xtratv.core.report

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.math.BigInteger
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * Links to the page of the site that shows a report. The report is in the link itself, after the mark that keeps it from the
 * site's server: a version, then its text, packed with [words] that this app and that page share, all of it written as one
 * number. A QR code holds digits best.
 */
class ReportLinks(private val words: ByteArray) {
    /** For as many lines of [trace] as the code can hold. */
    fun of(facts: Facts, trace: Trace?): String {
        fun link(kept: Int) = of(reportOf(facts, trace, kept))
        var fits = 0
        var most = minOf(trace?.lines.orEmpty().size, MOST_LINES)
        while (fits < most) {
            val kept = (fits + most + 1) / 2
            if (link(kept).length <= ADDRESS.length + MOST_DIGITS) fits = kept else most = kept - 1
        }
        return link(fits)
    }

    internal fun of(report: String): String {
        val packed = ByteArrayOutputStream()
        packed.write(VERSION)
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setDictionary(words)
        DeflaterOutputStream(packed, deflater).use { it.write(report.encodeToByteArray()) }
        deflater.end()
        return ADDRESS + BigInteger(1, packed.toByteArray())
    }

    /** What the page would read: null for a link that isn't whole, or not of this version. */
    internal fun textIn(link: String): String? {
        val digits = link.substringAfter(ADDRESS, "").takeIf { it.isNotEmpty() && it.all { digit -> digit in '0'..'9' } } ?: return null
        val packed = BigInteger(digits).toByteArray()
        if (packed.first().toInt() != VERSION) return null
        val inflater = Inflater(true)
        inflater.setDictionary(words)
        return try {
            InflaterInputStream(packed.inputStream(1, packed.size - 1), inflater).readBytes().decodeToString()
        } catch (_: IOException) {
            null
        } finally {
            inflater.end()
        }
    }

    private companion object {
        const val ADDRESS = "https://andrianleah.github.io/xtra-tv/report/#"

        /** Which words, and which way of packing. The page reads every version that was released. */
        const val VERSION = 1

        /** What a code of 89 modules a side holds after [ADDRESS] when it corrects little, which a sofa away is still read. */
        const val MOST_DIGITS = 1_609
    }
}
