package io.github.andrianleah.xtratv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class QuietlyTest {
    @Test
    fun aFailureIsNull() {
        assertEquals(7, quietly { 7 })
        assertNull(quietly { throw IOException("offline") })
    }

    @Test
    fun aCancellationAndACrashGoThrough() {
        assertThrows(CancellationException::class.java) { quietly { throw CancellationException("left") } }
        assertThrows(StackOverflowError::class.java) { quietly { throw StackOverflowError() } }
    }
}
