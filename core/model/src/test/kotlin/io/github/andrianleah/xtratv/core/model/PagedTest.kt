package io.github.andrianleah.xtratv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PagedTest {
    @Test
    fun readyHoldsItsItemsAndMore() {
        val ready = Paged.Ready(listOf("a"), More.Idle)

        assertEquals(listOf("a"), ready.items)
        assertEquals(More.Idle, ready.more)
        assertNotEquals(Paged.Loading, Paged.Empty)
        assertNotEquals(Paged.Empty, Paged.Unreachable)
        assertNotEquals(Paged.Loading, Paged.Unreachable)
    }
}
