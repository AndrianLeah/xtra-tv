package io.github.andrianleah.xtratv.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun versionsCodeAndCompare() {
        assertEquals(400L, Version.parse("v0.4.0")!!.code)
        assertEquals(11002L, Version.parse("1.10.2")!!.code)
        assertTrue(Version.parse("v0.4.0")!! > Version.parse("v0.3.12")!!)
        assertEquals("0.4.0", Version.parse("v0.4.0").toString())
    }

    /** Review Focus 2: only plain vX.Y.Z tags are versions; anything else is never offered. */
    @Test
    fun oddTagsAreNotVersions() {
        assertNull(Version.parse("v0.4"))
        assertNull(Version.parse("v0.4.0-rc1"))
        assertNull(Version.parse("v0.100.0"))
        assertNull(Version.parse("latest"))
    }
}
