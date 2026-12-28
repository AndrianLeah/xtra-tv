package io.github.andrianleah.xtratv.core.report

import org.junit.Assert.assertEquals
import org.junit.Test

/** An error as lines: its class, where it was thrown, and what it was wrapped in. */
class TraceTest {
    private fun <E : Throwable> E.at(vararg frames: StackTraceElement): E = apply { stackTrace = frames.toList().toTypedArray() }
    private fun frame(place: String, line: Int, file: String? = "r8-map-id-73785e5fc80c8be602c29f00") =
        StackTraceElement(place.substringBeforeLast('.'), place.substringAfterLast('.'), file, line)

    private val draw = frame("com.example.Card.draw", 12)
    private val row = frame("com.example.Row.show", 30)
    private val loop = frame("android.os.Looper.loop", 193)

    @Test
    fun itSaysTheClassAndEachPlaceNotTheFile() = assertEquals(listOf("java.lang.IllegalStateException", "at com.example.Card.draw:12", "at android.os.Looper.loop:193"), IllegalStateException("Ten hours on an empty beach").at(draw, loop).trace().lines)

    @Test
    fun itSaysWhatMayBeSaid() = assertEquals(listOf("java.lang.IndexOutOfBoundsException: Index: 5, Size: 3", "at com.example.Card.draw:12"), IndexOutOfBoundsException("Index: 5, Size: 3").at(draw).trace().lines)

    @Test
    fun aPlaceWithoutALineOrInNativeCodeSaysSo() = assertEquals(listOf("java.lang.Error", "at com.example.Card.draw", "at android.os.MessageQueue.nativePollOnce:native"), Error().at(frame("com.example.Card.draw", -1), frame("android.os.MessageQueue.nativePollOnce", -2)).trace().lines)

    @Test
    fun theCauseComesFirstAndWhatTheyShareIsSaidOnce() {
        val cause = NullPointerException("a title").at(draw, row, loop)
        val whole = RuntimeException("a title", cause).at(frame("com.example.Page.open", 7), row, loop)
        assertEquals(listOf(
                "java.lang.NullPointerException", "at com.example.Card.draw:12", "at com.example.Row.show:30", "at android.os.Looper.loop:193",
                "wrapped in java.lang.RuntimeException", "at com.example.Page.open:7",
            ), whole.trace().lines)
    }

    @Test
    fun anErrorWithoutPlacesIsItsClass() = assertEquals(listOf("java.lang.StackOverflowError"), StackOverflowError().at().trace().lines)

    @Test
    fun ofAnEndlessRecursionOnlyTheEndsStay() {
        val lines = StackOverflowError().at(draw, *Array(200_000) { row }, loop).trace().lines
        assertEquals(1_001, lines.size)
        assertEquals("at com.example.Card.draw:12", lines[1])
        assertEquals("at android.os.Looper.loop:193", lines.last())
    }

    @Test
    fun twoThatAreEachOthersCauseComeToAnEnd() {
        val one = IllegalStateException().at(draw)
        val other = IllegalArgumentException(one).at(row)
        one.initCause(other)
        assertEquals(listOf(
                "java.lang.IllegalArgumentException", "at com.example.Row.show:30",
                "wrapped in java.lang.IllegalStateException", "at com.example.Card.draw:12",
            ), one.trace().lines)
    }
}
