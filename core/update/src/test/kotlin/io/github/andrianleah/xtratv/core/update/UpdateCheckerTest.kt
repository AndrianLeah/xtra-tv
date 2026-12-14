package io.github.andrianleah.xtratv.core.update

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateCheckerTest {
    private fun release(version: String) = Release(Version.parse(version)!!, listOf("note"), "https://github.test/xtra-tv-$version.apk", 1_000)
    private fun checker(installed: String, source: ReleaseSource) = UpdateChecker(source, { Version.parse(installed)!! }, clock = { 1_000L })

    @Test
    fun newerIsAvailable() = runTest {
        val newer = release("0.4.0")
        val checker = checker("0.3.2") { newer }
        assertEquals(CheckStatus.Available(newer, 1_000L), checker.check())
        assertEquals(newer, checker.offered())
    }

    /** Review Focus 2. */
    @Test
    fun sameOrOlderIsUpToDate() = runTest {
        assertEquals(CheckStatus.UpToDate(1_000L), checker("0.4.0") { release("0.4.0") }.check())
        assertEquals(CheckStatus.UpToDate(1_000L), checker("0.4.0") { release("0.3.9") }.check())
    }

    /** Review Focus 1: no network or a rate limit is a status, never a crash. */
    @Test
    fun unreachableIsFailedNotACrash() = runTest {
        val checker = checker("0.3.2") { throw IOException("offline") }
        assertEquals(CheckStatus.Failed(1_000L), checker.check())
        assertEquals(CheckStatus.Failed(1_000L), checker.status.value)
        assertNull(checker.offered())
    }

    @Test
    fun noReleaseIsUpToDate() = runTest {
        assertEquals(CheckStatus.UpToDate(1_000L), checker("0.3.2") { null }.check())
    }

    @Test
    fun laterIsNotOfferedAgain() = runTest {
        val newer = release("0.4.0")
        val checker = checker("0.3.2") { newer }
        checker.check()
        checker.dismiss(newer.version)
        assertNull(checker.offered())
        assertEquals(CheckStatus.Available(newer, 1_000L), checker.status.value)
    }

    @Test
    fun checksDoNotOverlap() = runTest {
        val gate = CompletableDeferred<Unit>()
        var asked = 0
        val checker = checker("0.3.2") { asked++; gate.await(); release("0.4.0") }
        val first = launch { checker.check() }
        val second = launch { checker.check() }
        runCurrent()
        assertEquals(CheckStatus.Checking, checker.status.value)
        gate.complete(Unit)
        first.join(); second.join()
        assertEquals(1, asked)
    }
}
