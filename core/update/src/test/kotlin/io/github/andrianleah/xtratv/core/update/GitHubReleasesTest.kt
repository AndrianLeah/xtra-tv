package io.github.andrianleah.xtratv.core.update

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Fixtures hand-written in the shape of GitHub's `releases/latest`, checked against a public repository on 2026-12-14. */
class GitHubReleasesTest {
    private val server = MockWebServer()
    private lateinit var releases: GitHubReleases

    private fun fixture(name: String) = javaClass.classLoader!!.getResource("github/$name")!!.readText()

    @Before
    fun setUp() {
        server.start()
        releases = GitHubReleases(OkHttpClient(), server.url("/repos/AndrianLeah/xtra-tv/releases/latest").toString())
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun latestReleaseIsParsed() = runTest {
        server.enqueue(MockResponse().setBody(fixture("latest.json")))
        val release = releases.latest()!!
        assertEquals(Version(0, 4, 0), release.version)
        assertTrue(release.apkUrl.endsWith("/xtra-tv-0.4.0.apk"))
        assertEquals(16_357_785L, release.apkSize)
        assertEquals(3, release.notes.size)
        val request = server.takeRequest()
        assertEquals("application/vnd.github+json", request.getHeader("Accept"))
        assertTrue(request.getHeader("User-Agent")!!.startsWith("XtraTV/"))
    }

    @Test
    fun notesBecomeBulletLines() {
        assertEquals(
            listOf("Chat beside the video is now the default", "7TV zero-width emotes", "Faster start on followed channels"),
            releaseNotes("## What's new\r\n- Chat beside the video is now the default\r\n* 7TV zero-width emotes\r\n\r\nFaster start on followed channels"),
        )
        assertEquals(6, releaseNotes((1..9).joinToString("\n") { "- note $it" }).size)
        assertEquals(emptyList<String>(), releaseNotes(null))
    }

    @Test
    fun noReleaseYetIsNone() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"Not Found"}"""))
        assertNull(releases.latest())
    }

    /** Review Focus 2. */
    @Test
    fun releaseWithoutApkIsNone() = runTest {
        server.enqueue(MockResponse().setBody(fixture("latest_no_apk.json")))
        assertNull(releases.latest())
    }
}
