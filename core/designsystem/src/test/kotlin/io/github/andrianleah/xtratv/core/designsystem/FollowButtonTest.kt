package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.andrianleah.xtratv.core.model.FollowPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Mockups "Follow, state by state" and "Pressing the heart": a red heart of its own, on a channel page and in the player. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class FollowButtonTest {
    @get:Rule val compose = createComposeRule()
    private var presses = 0

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme { content() }
    }

    /** Both sizes in one state: the Large pill tagged "[prefix]large", the round Icon tagged "[prefix]icon". */
    @Composable
    private fun Both(followed: Boolean, phase: FollowPhase = FollowPhase.Settled, prefix: String = "") = Column {
        FollowButton(followed, phase, onClick = { presses++ }, modifier = Modifier.testTag("${prefix}large"))
        FollowButton(followed, phase, onClick = { presses++ }, modifier = Modifier.testTag("${prefix}icon"), size = FollowButtonSize.Icon)
    }

    private fun showBoth(followed: Boolean) = show { Both(followed) }

    private val noText = SemanticsMatcher.keyNotDefined(SemanticsProperties.Text)

    /** With the clock stopped: [count] frames, each with its effects run. */
    private fun frames(count: Int) = repeat(count) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    /** A pixel inside the button's left end, clear of the heart even when it pops. */
    private fun inside(tag: String): Color {
        val image = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        return image[image.height / 5, image.height / 2]
    }

    private fun assertClose(what: String, expected: Color, actual: Color) {
        listOf(expected.red to actual.red, expected.green to actual.green, expected.blue to actual.blue).forEach { (e, a) ->
            assertEquals("$what: $expected, not $actual", e, a, 0.02f)
        }
    }

    @Test
    fun notFollowedSaysFollow() {
        showBoth(followed = false)
        compose.onNodeWithTag("large").assertTextEquals("Follow")
        compose.onNodeWithTag("icon").assertContentDescriptionEquals("Follow").assert(noText)
    }

    @Test
    fun followedSaysFollowing() {
        showBoth(followed = true)
        compose.onNodeWithTag("large").assertTextEquals("Following")
        compose.onNodeWithTag("icon").assertContentDescriptionEquals("Following").assert(noText)
    }

    /** Twitch said no, to a follow or to an unfollow: a press tries again. */
    @Test
    fun failedSaysTryAgain() {
        show {
            Column {
                Both(followed = false, phase = FollowPhase.Failed, prefix = "follow-")
                Both(followed = true, phase = FollowPhase.Failed, prefix = "unfollow-")
            }
        }
        for (prefix in listOf("follow-", "unfollow-")) {
            compose.onNodeWithTag("${prefix}large").assertTextEquals("Try again")
            compose.onNodeWithTag("${prefix}icon").assertContentDescriptionEquals("Try again").assert(noText)
        }
    }

    @Test
    fun aPressCallsOnClick() {
        showBoth(followed = false)
        compose.onNodeWithTag("large").performClick()
        compose.onNodeWithTag("icon").performClick()
        assertEquals(2, presses)
    }

    /** Dimmed while Twitch answers, it keeps the focus where it is, and a press still reaches the state, which ignores it. */
    @Test
    fun workingStillTakesFocus() {
        val large = FocusRequester()
        val icon = FocusRequester()
        show {
            Column {
                FollowButton(true, FollowPhase.Working, onClick = { presses++ }, modifier = Modifier.testTag("large").focusRequester(large))
                FollowButton(true, FollowPhase.Working, onClick = { presses++ }, modifier = Modifier.testTag("icon").focusRequester(icon), size = FollowButtonSize.Icon)
            }
        }
        compose.runOnIdle { large.requestFocus() }
        compose.onNodeWithTag("large").assertIsFocused().performClick()
        compose.runOnIdle { icon.requestFocus() }
        compose.onNodeWithTag("icon").assertIsFocused().performClick()
        assertEquals(2, presses)
    }

    /** Follow's own red, never the accent; the empty heart sits on a button's grey. */
    @Test
    fun followedIsFollowsOwnRed() {
        var grey = Color.Unspecified
        show {
            grey = MaterialTheme.colorScheme.secondaryContainer
            Column {
                FollowButton(false, FollowPhase.Settled, {}, Modifier.testTag("large-off"))
                FollowButton(true, FollowPhase.Settled, {}, Modifier.testTag("large-on"))
                FollowButton(false, FollowPhase.Settled, {}, Modifier.testTag("icon-off"), FollowButtonSize.Icon)
                FollowButton(true, FollowPhase.Settled, {}, Modifier.testTag("icon-on"), FollowButtonSize.Icon)
            }
        }
        fun edge(tag: String): Color {
            val image = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            // Inside the left end, clear of the heart: the pill's round end, or the round one's side.
            return image[image.height / 2 - image.height / 3, image.height / 2]
        }
        assertEquals(grey, edge("large-off"))
        assertEquals(grey, edge("icon-off"))
        assertEquals(XtraTheme.colors.follow, edge("large-on"))
        assertEquals(XtraTheme.colors.follow, edge("icon-on"))
    }

    /**
     * After [FLYING] frames: whether red little hearts show past the round one's edge, in the "room" around it (a round
     * button the size of `control/regular`, centred in it).
     */
    private fun heartsOutside(): Boolean {
        frames(FLYING)
        val half = with(compose.density) { XtraTheme.size.controlRegular.toPx() } / 2
        val image = compose.onNodeWithTag("room").captureToImage().toPixelMap()
        val centre = image.width / 2
        return (0 until image.height).any { y ->
            (0 until image.width).any { x ->
                val pixel = image[x, y]
                maxOf(abs(x - centre), abs(y - centre)) > half + 2 && pixel.alpha > 0.5f && pixel.red > 0.6f && pixel.green < 0.4f
            }
        }
    }

    /**
     * Six little hearts fly out of a follow from a press (followed and working at once, as `FollowToggle` shows it), past
     * the round one's edge. Never when it first shows a state, and never from an unfollow.
     */
    @Test
    fun theHeartsFlyOnlyFromAPress() {
        val followed = mutableStateOf(true)
        val phase = mutableStateOf(FollowPhase.Settled)
        // The clock stands still from the start: a burst on the first showing would be over before the first look.
        compose.mainClock.autoAdvance = false
        show {
            Box(Modifier.testTag("room").padding(XtraTheme.size.shapeBurst / 2)) {
                FollowButton(followed.value, phase.value, {}, size = FollowButtonSize.Icon)
            }
        }
        assertFalse("first shown followed", heartsOutside())
        followed.value = false
        phase.value = FollowPhase.Working
        assertFalse("an unfollow", heartsOutside())
        phase.value = FollowPhase.Settled
        frames(SETTLED)
        followed.value = true
        phase.value = FollowPhase.Working
        assertTrue("a follow from a press", heartsOutside())
    }

    /**
     * Twitch's answer changed while the button showed (a follow made on another screen, asked again on return): followed
     * without working is no press. It turns into the cookie, with no hearts and no burst.
     */
    @Test
    fun aRefreshThatFindsItFollowedDoesNotBurst() {
        val followed = mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        show {
            Column {
                Box(Modifier.testTag("room").padding(XtraTheme.size.shapeBurst / 2)) {
                    FollowButton(followed.value, FollowPhase.Settled, {}, Modifier.testTag("refreshed"), FollowButtonSize.Icon)
                }
                // Followed from the start: the cookie, at rest. Placed as the other one, so its edges are drawn alike.
                Box(Modifier.padding(XtraTheme.size.shapeBurst / 2)) {
                    FollowButton(true, FollowPhase.Settled, {}, Modifier.testTag("cookie"), FollowButtonSize.Icon)
                }
            }
        }
        frames(2)
        followed.value = true
        assertFalse("hearts from a refresh", heartsOutside())
        frames(SETTLED)
        val cookie = compose.onNodeWithTag("cookie").captureToImage().toPixelMap()
        val refreshed = compose.onNodeWithTag("refreshed").captureToImage().toPixelMap()
        val off = (0 until cookie.height).sumOf { y ->
            (0 until cookie.width).count { x ->
                val a = cookie[x, y]
                val b = refreshed[x, y]
                maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue), abs(a.alpha - b.alpha)) > 0.02f
            }
        }
        assertEquals("pixels off the cookie once settled", 0, off)
    }

    /**
     * A follow shows at once, still working while Twitch answers: its burst stays in full red (mockup "Pressing the
     * heart"), and the button dims only if Twitch has not answered once the burst has settled. An unfollow has no burst
     * and dims at once.
     */
    @Test
    fun aPressBurstsAtFullColourWhileWorking() {
        val followed = mutableStateOf(false)
        val phase = mutableStateOf(FollowPhase.Settled)
        var grey = Color.Unspecified
        compose.mainClock.autoAdvance = false
        show {
            grey = MaterialTheme.colorScheme.secondaryContainer
            Column(Modifier.testTag("room").padding(XtraTheme.size.shapeBurst / 2)) {
                FollowButton(followed.value, phase.value, {}, Modifier.testTag("icon"), FollowButtonSize.Icon)
                FollowButton(followed.value, phase.value, {}, Modifier.testTag("large"))
            }
        }
        frames(2)
        val page = compose.onNodeWithTag("room").captureToImage().toPixelMap()[1, 1]
        fun dimmed(colour: Color) = colour.copy(alpha = XtraTheme.opacity.working).compositeOver(page)
        val red = XtraTheme.colors.follow

        followed.value = true
        phase.value = FollowPhase.Working
        repeat(FLYING) { frame ->
            frames(1)
            for (tag in listOf("icon", "large")) {
                val pixel = inside(tag)
                // Grey only until it shows the follow; from then on full red, never dimmed.
                assertTrue("$tag, bursting, frame $frame: $pixel", pixel == red || pixel == grey)
            }
        }
        assertEquals("the round one, bursting", red, inside("icon"))
        assertEquals("the pill, bursting", red, inside("large"))

        frames(SETTLED)
        assertClose("the round one, still working after the burst", dimmed(red), inside("icon"))
        assertClose("the pill, still working after the burst", dimmed(red), inside("large"))

        phase.value = FollowPhase.Settled
        frames(SETTLED)
        assertEquals("answered", red, inside("icon"))
        followed.value = false
        phase.value = FollowPhase.Working
        frames(FADED)
        assertClose("the round one, unfollowing", dimmed(grey), inside("icon"))
        assertClose("the pill, unfollowing", dimmed(grey), inside("large"))
    }

    /** On Large the little hearts fly in front of the pill, across its label, so they show as around the round one. */
    @Test
    fun onLargeTheHeartsFlyInFront() {
        val followed = mutableStateOf(false)
        val phase = mutableStateOf(FollowPhase.Settled)
        compose.mainClock.autoAdvance = false
        show { FollowButton(followed.value, phase.value, {}, Modifier.testTag("large")) }
        frames(2)
        fun whiteOnTheLabel(): Int {
            val button = compose.onNodeWithTag("large").fetchSemanticsNode().boundsInRoot
            val label = compose.onNodeWithText("Following", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val image = compose.onNodeWithTag("large").captureToImage().toPixelMap()
            val xs = (label.left - button.left).toInt().coerceAtLeast(0) until (label.right - button.left).toInt().coerceAtMost(image.width)
            val ys = (label.top - button.top).toInt().coerceAtLeast(0) until (label.bottom - button.top).toInt().coerceAtMost(image.height)
            return ys.sumOf { y -> xs.count { x -> image[x, y].let { it.red > 0.9f && it.green > 0.9f && it.blue > 0.9f } } }
        }
        // A press: followed and working at once. Twitch answers while the hearts fly, so nothing is dimmed after.
        followed.value = true
        phase.value = FollowPhase.Working
        frames(FLYING)
        val flying = whiteOnTheLabel()
        phase.value = FollowPhase.Settled
        frames(SETTLED)
        val landed = whiteOnTheLabel()
        assertTrue("$flying white pixels on the label while the hearts fly, $landed after", flying < landed)
    }

    /** Mockup "Channel — unfollow": the name in the question, Cancel first, Back cancels. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun unfollowAsksWithTheName() {
        val answers = mutableListOf<String>()
        show { UnfollowDialog("lunaplays", onConfirm = { answers += "unfollow" }, onCancel = { answers += "cancel" }) }
        compose.onNodeWithText("Unfollow lunaplays?").assertIsDisplayed()
        compose.onNodeWithText("They leave your Following. Following them again later starts a new follow date.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsFocused().performKeyInput { pressKey(Key.Back) }
        assertEquals(listOf("cancel"), answers)
        compose.onNodeWithText("Unfollow").performClick()
        assertEquals(listOf("cancel", "unfollow"), answers)
    }

    /** A category's unfollow says what leaving means for a category, in the same dialog. */
    @Test
    fun unfollowCanSayAnotherBody() {
        show { UnfollowDialog("Chess", onConfirm = {}, onCancel = {}, body = "It leaves your Followed categories.") }
        compose.onNodeWithText("Unfollow Chess?").assertIsDisplayed()
        compose.onNodeWithText("It leaves your Followed categories.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsFocused()
    }

    private companion object {
        /** Frames enough for the hearts to leave the round one, short of their fading (about 160 ms). */
        const val FLYING = 10

        /** Frames enough for the dim to fade in on its effects spring (about 320 ms). */
        const val FADED = 20

        /** Frames enough for every spring to settle (about 2 s). */
        const val SETTLED = 120
    }
}
