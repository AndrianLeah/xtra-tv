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
    private fun Both(followed: Boolean, working: Boolean = false, failed: Boolean = false, prefix: String = "") = Column {
        FollowButton(followed, working, failed, onClick = { presses++ }, modifier = Modifier.testTag("${prefix}large"))
        FollowButton(followed, working, failed, onClick = { presses++ }, modifier = Modifier.testTag("${prefix}icon"), size = FollowButtonSize.Icon)
    }

    private fun showBoth(followed: Boolean) = show { Both(followed) }

    private val noText = SemanticsMatcher.keyNotDefined(SemanticsProperties.Text)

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
                Both(followed = false, failed = true, prefix = "follow-")
                Both(followed = true, failed = true, prefix = "unfollow-")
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
                FollowButton(true, working = true, failed = false, onClick = { presses++ }, modifier = Modifier.testTag("large").focusRequester(large))
                FollowButton(true, working = true, failed = false, onClick = { presses++ }, modifier = Modifier.testTag("icon").focusRequester(icon), size = FollowButtonSize.Icon)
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
                FollowButton(false, false, false, {}, Modifier.testTag("large-off"))
                FollowButton(true, false, false, {}, Modifier.testTag("large-on"))
                FollowButton(false, false, false, {}, Modifier.testTag("icon-off"), FollowButtonSize.Icon)
                FollowButton(true, false, false, {}, Modifier.testTag("icon-on"), FollowButtonSize.Icon)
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
     * Six little hearts fly out of a follow from a press, past the round one's edge. Never when it first shows a state,
     * and never from an unfollow.
     */
    @Test
    fun theHeartsFlyOnlyFromAPress() {
        val followed = mutableStateOf(true)
        // The clock stands still from the start: a burst on the first showing would be over before the first look.
        compose.mainClock.autoAdvance = false
        show {
            Box(Modifier.testTag("room").padding(XtraTheme.size.shapeBurst / 2)) {
                FollowButton(followed.value, false, false, {}, size = FollowButtonSize.Icon)
            }
        }
        val half = with(compose.density) { XtraTheme.size.controlRegular.toPx() } / 2
        fun frames(count: Int) = repeat(count) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        fun heartsOutside(): Boolean {
            frames(FLYING)
            val image = compose.onNodeWithTag("room").captureToImage().toPixelMap()
            val centre = image.width / 2
            return (0 until image.height).any { y ->
                (0 until image.width).any { x ->
                    val pixel = image[x, y]
                    maxOf(abs(x - centre), abs(y - centre)) > half + 2 && pixel.alpha > 0.5f && pixel.red > 0.6f && pixel.green < 0.4f
                }
            }
        }
        assertFalse("first shown followed", heartsOutside())
        followed.value = false
        assertFalse("an unfollow", heartsOutside())
        frames(SETTLED)
        followed.value = true
        assertTrue("a follow from a press", heartsOutside())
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

    private companion object {
        /** Frames enough for the hearts to leave the round one, short of their fading (about 160 ms). */
        const val FLYING = 10

        /** Frames enough for every spring to settle (about 2 s). */
        const val SETTLED = 120
    }
}
