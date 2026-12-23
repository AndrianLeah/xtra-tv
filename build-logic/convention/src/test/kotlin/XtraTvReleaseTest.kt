import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as `core:update`'s `VersionTest`: the two formulas must agree. */
class XtraTvReleaseTest {
    @Test
    fun versionsCodeAndCompare() {
        assertEquals(400, versionCodeOf("0.4.0"))
        assertEquals(11002, versionCodeOf("1.10.2"))
        assertTrue(versionCodeOf("0.4.0") > versionCodeOf("0.3.12"))
    }

    @Test
    fun onlyPlainVersionsBuild() {
        for (name in listOf("0.4", "0.4.0-rc1", "0.100.0", "0.0.100", "latest", "v0.4.0")) {
            assertThrows(name, RuntimeException::class.java) { versionCodeOf(name) }
        }
    }
}
