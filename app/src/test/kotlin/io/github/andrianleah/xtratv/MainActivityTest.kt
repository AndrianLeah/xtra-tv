package io.github.andrianleah.xtratv

import dagger.Lazy
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import javax.inject.Inject

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    /** Whatever is made as the app starts can be what crashed: made before the report shows, no report ever would. */
    @Test
    fun nothingIsMadeBeforeTheReportOfACrashButTheReports() {
        val given = MainActivity::class.java.declaredFields.filter { it.isAnnotationPresent(Inject::class.java) }
        assertEquals(listOf("reports"), given.filter { it.type != Lazy::class.java }.map { it.name })
    }
}
