package io.github.andrianleah.xtratv.core.update

/**
 * A release version, from a plain `vX.Y.Z` tag. Its [code] is the APK's version code, `X*10000 + Y*100 + Z`, the
 * same formula the release build uses (build-logic `versionCodeOf`), so a newer tag is always a higher code.
 */
data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    val code: Long get() = major * 10_000L + minor * 100L + patch

    override fun compareTo(other: Version): Int = code.compareTo(other.code)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        private val PLAIN = Regex("""v?(\d+)\.(\d+)\.(\d+)""")

        /** `vX.Y.Z` or `X.Y.Z` with minor and patch below 100; anything else (pre-releases included) is null. */
        fun parse(text: String): Version? {
            val (major, minor, patch) = PLAIN.matchEntire(text.trim())?.destructured ?: return null
            val version = Version(major.toIntOrNull() ?: return null, minor.toIntOrNull() ?: return null, patch.toIntOrNull() ?: return null)
            return version.takeIf { it.minor < 100 && it.patch < 100 }
        }
    }
}
