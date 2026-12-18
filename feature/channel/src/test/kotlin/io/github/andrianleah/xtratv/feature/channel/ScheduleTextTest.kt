package io.github.andrianleah.xtratv.feature.channel

import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** A schedule row's day and time, in the TV's time zone and language (mockup "Channel — Schedule, the next streams"). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ScheduleTextTest {
    @get:Rule val compose = createComposeRule()

    private val rome = ZoneId.of("Europe/Rome")
    private val utc = ZoneId.of("UTC")

    private fun segment(start: String, end: String?, cancelled: Boolean = false) =
        ScheduleSegment("1", "Ranked grind", Instant.parse(start), end?.let(Instant::parse), cancelled, "League of Legends", null)

    /** A segment seen at [now] on a TV in [zone] and [locale], its clock set to 24 hours or not ([use24Hour]). */
    private data class Case(val segment: ScheduleSegment, val now: String, val zone: ZoneId, val locale: Locale = Locale.UK, val use24Hour: Boolean = true)

    /** What [scheduleTime] says in each case, composed once. */
    private fun shown(vararg cases: Case): List<String> {
        var texts = emptyList<String>()
        compose.setContent { texts = cases.map { scheduleTime(it.segment, Instant.parse(it.now), it.zone, it.locale, "Today", it.use24Hour) } }
        compose.waitForIdle()
        return texts
    }

    @Test
    fun todaySaysToday() {
        // 08:30 and 12:30 UTC are 09:30 and 13:30 in Rome.
        val segment = segment("2026-12-17T08:30:00Z", "2026-12-17T12:30:00Z")
        assertEquals(listOf("Today · 09:30 – 13:30"), shown(Case(segment, "2026-12-17T07:00:00Z", rome)))
    }

    /**
     * Thursday 17 December at 23:30 UTC is Friday in Rome. At ten past midnight in Rome, a stream at 01:30 is today's,
     * though in UTC it is still Thursday and the stream Friday's.
     */
    @Test
    fun daysAreTheTvsDays() {
        val late = segment("2026-12-17T23:30:00Z", "2026-12-18T03:30:00Z")
        val afterMidnight = segment("2026-12-18T00:30:00Z", "2026-12-18T04:00:00Z")
        val wednesday = "2026-12-16T12:00:00Z"
        val midnightInRome = "2026-12-17T23:10:00Z"
        assertEquals(
            listOf("Fri, 18 Dec · 00:30 – 04:30", "Thu, 17 Dec · 23:30 – 03:30", "Today · 01:30 – 05:00", "Fri, 18 Dec · 00:30 – 04:00"),
            shown(Case(late, wednesday, rome), Case(late, wednesday, utc), Case(afterMidnight, midnightInRome, rome), Case(afterMidnight, midnightInRome, utc)),
        )
    }

    @Test
    fun theDayIsInTheTvsLanguage() {
        val segment = segment("2026-12-18T13:00:00Z", "2026-12-18T20:00:00Z")
        assertEquals(listOf("ven 18 dic · 14:00 – 21:00"), shown(Case(segment, "2026-12-16T12:00:00Z", rome, Locale.ITALIAN)))
    }

    /** The hours follow the TV's 24-hour setting, not only its language: an American TV can show 21:00. */
    @Test
    fun theHoursFollowTheTvsClock() {
        val segment = segment("2026-12-18T21:00:00Z", "2026-12-18T23:30:00Z")
        val wednesday = "2026-12-16T12:00:00Z"
        assertEquals(
            listOf("Fri, Dec 18 · 21:00 – 23:30", "Fri, Dec 18 · 9:00 PM – 11:30 PM"),
            shown(Case(segment, wednesday, utc, Locale.US, use24Hour = true), Case(segment, wednesday, utc, Locale.US, use24Hour = false)),
        )
    }

    @Test
    fun noEndSaysFrom() {
        val segment = segment("2026-12-18T13:00:00Z", null)
        assertEquals(listOf("Fri, 18 Dec · from 14:00"), shown(Case(segment, "2026-12-16T12:00:00Z", rome)))
    }

    /** Started yesterday and not over yet, with an end or without one; never before its start, nor from its end on. */
    @Test
    fun aSegmentUnderWaySinceYesterdaySaysNow() {
        val now = Instant.parse("2026-12-17T01:00:00Z")
        assertTrue(underWay(segment("2026-12-16T22:00:00Z", "2026-12-17T04:00:00Z"), now))
        assertTrue(underWay(segment("2026-12-16T22:00:00Z", null), now))
        assertTrue(underWay(segment("2026-12-17T01:00:00Z", "2026-12-17T04:00:00Z"), now))
        assertFalse(underWay(segment("2026-12-17T02:00:00Z", "2026-12-17T04:00:00Z"), now))
        assertFalse(underWay(segment("2026-12-16T20:00:00Z", "2026-12-17T01:00:00Z"), now))
    }

    @Test
    fun aCancelledSegmentIsNotNow() {
        val now = Instant.parse("2026-12-17T01:00:00Z")
        assertFalse(underWay(segment("2026-12-16T22:00:00Z", "2026-12-17T04:00:00Z", cancelled = true), now))
        assertFalse(underWay(segment("2026-12-16T22:00:00Z", null, cancelled = true), now))
    }
}
