package io.github.andrianleah.xtratv.core.update

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkDownloaderTest {
    @get:Rule val folder = TemporaryFolder()
    private val server = MockWebServer()

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.shutdown()

    private fun release(size: Long) = Release(Version(0, 4, 0), emptyList(), server.url("/xtra-tv-0.4.0.apk").toString(), size)
    private fun body(bytes: Int) = Buffer().write(ByteArray(bytes) { it.toByte() })

    @Test
    fun downloadReportsProgressThenTheFile() = runTest {
        server.enqueue(MockResponse().setBody(body(600_000)))
        val dir = folder.newFolder("update")
        val steps = ApkDownloader(OkHttpClient(), dir).download(release(600_000)).toList()

        val progress = steps.filterIsInstance<Download.Progress>()
        assertTrue("progress before the end: $steps", progress.isNotEmpty())
        assertEquals(progress.map { it.bytes }.sorted(), progress.map { it.bytes })
        assertTrue(progress.all { it.total == 600_000L })
        val done = steps.last() as Download.Done
        assertEquals("xtra-tv-0.4.0.apk", done.file.name)
        assertEquals(600_000L, done.file.length())
    }

    /** Review Focus 3: a download that ends short is a failure, and leaves nothing behind. */
    @Test
    fun truncatedDownloadFailsAndDeletesTheFile() = runTest {
        server.enqueue(MockResponse().setBody(body(300_000)))
        val dir = folder.newFolder("update")
        val steps = ApkDownloader(OkHttpClient(), dir).download(release(600_000)).toList()

        assertEquals(Download.Failed(300_000, 600_000), steps.last())
        assertEquals(emptyList<String>(), dir.list()!!.toList())
    }

    @Test
    fun cleanRemovesLeftovers() {
        val dir = folder.newFolder("update")
        dir.resolve("xtra-tv-0.3.0.apk").writeText("old")
        ApkDownloader(OkHttpClient(), dir).clean()
        assertEquals(emptyList<String>(), dir.list()!!.toList())
    }
}
