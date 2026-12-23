package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Rule 4: the button with focus widens and the others give it room, so the group stays where it is. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ButtonGroupTest {
    @get:Rule val compose = createComposeRule()
    private val first = FocusRequester()
    private var pressed = ""

    private fun show() = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            ButtonGroup(
                listOf(
                    GroupButton(R.drawable.ic_chat, "Chat", "Chat", Modifier.focusRequester(first).testTag("a")) { pressed = "a" },
                    GroupButton(R.drawable.ic_quality, "1080p60", "Quality", Modifier.testTag("b")) { pressed = "b" },
                    GroupButton(R.drawable.ic_info, null, "Info", Modifier.testTag("c")) { pressed = "c" },
                ),
                Modifier.testTag("group"),
            )
        }
    }

    private fun width(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().size.width

    @Test
    fun theOneWithFocusIsWiderAndTheGroupKeepsItsWidth() {
        show()
        val before = listOf("group", "a", "b").map(::width)
        compose.runOnIdle { first.requestFocus() }
        compose.waitForIdle()
        compose.onNodeWithTag("a").assertIsFocused()
        val after = listOf("group", "a", "b").map(::width)
        assertTrue("$before → $after", after[1] > before[1] && after[2] < before[2])
        assertEquals("the group", before[0], after[0])
    }

    /**
     * With two to six members, the player's counts, the group keeps its width to the px: at rest, while the focus comes
     * in, moves along and leaves, and on every frame of the widening between.
     */
    @Test
    fun theGroupKeepsItsWidthToThePxOnEveryFrame() {
        val count = mutableIntStateOf(2)
        val requests = List(6) { FocusRequester() }
        val outside = FocusRequester()
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                Column {
                    // Somewhere for the focus to be that is not the group.
                    Box(Modifier.size(40.px).focusRequester(outside).focusable().testTag("outside"))
                    ButtonGroup(List(count.intValue) { GroupButton(R.drawable.ic_chat, "Chat", "member $it", Modifier.focusRequester(requests[it])) {} }, Modifier.testTag("group"))
                }
            }
        }
        for (n in 2..6) {
            compose.runOnIdle {
                outside.requestFocus()
                count.intValue = n
            }
            compose.waitForIdle()
            compose.onNodeWithTag("outside").assertIsFocused()
            val rest = width("group")
            compose.mainClock.autoAdvance = false
            for ((name, target) in listOf("member 0" to requests[0], "member ${n - 1}" to requests[n - 1], "outside" to outside)) {
                compose.runOnIdle { target.requestFocus() }
                repeat(40) { frame ->
                    compose.mainClock.advanceTimeByFrame()
                    assertEquals("$n members, focus on $name, frame $frame", rest, width("group"))
                }
                (if (name == "outside") compose.onNodeWithTag("outside") else compose.onNodeWithContentDescription(name)).assertIsFocused()
            }
            compose.mainClock.autoAdvance = true
        }
    }

    /** A button that comes in before the focused one (a video's chapters, known late) does not take its focus. */
    @Test
    fun aButtonThatComesInLeavesTheFocusWhereItWas() {
        val chapters = mutableStateOf(false)
        val info = FocusRequester()
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                ButtonGroup(
                    listOfNotNull(
                        GroupButton(null, "Chat", "Chat", id = "chat") {},
                        GroupButton(null, "Chapters", "Chapters", id = "chapters") {}.takeIf { chapters.value },
                        GroupButton(null, "Info", "Info", Modifier.focusRequester(info).testTag("info"), id = "info") {},
                    ),
                )
            }
        }
        compose.runOnIdle { info.requestFocus() }
        compose.waitForIdle()
        val wide = width("info")
        compose.runOnIdle { chapters.value = true }
        compose.waitForIdle()
        compose.onNodeWithTag("info").assertIsFocused()
        assertEquals("still the wide one", wide, width("info"))
    }

    /** Pause becomes Play when pressed: the same button, which keeps the focus. */
    @Test
    fun aButtonThatChangesItsNameKeepsTheFocus() {
        val paused = mutableStateOf(false)
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                val name = if (paused.value) "Play" else "Pause"
                ButtonGroup(listOf(GroupButton(null, name, name, Modifier.focusRequester(first).testTag("p"), id = "pause") { paused.value = true }))
            }
        }
        compose.runOnIdle { first.requestFocus() }
        compose.onNodeWithTag("p").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Play", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("p").assertIsFocused()
    }

    /** A label that is the button's name is read once, not twice. */
    @Test
    fun aLabelThatIsTheNameIsReadOnce() {
        show()
        fun hidden(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().config.contains(SemanticsProperties.HideFromAccessibility)
        assertTrue("the name again", hidden("Chat"))
        assertFalse("a label that says more than the name", hidden("1080p60"))
    }

    /** A member at rest is Regular (80 px) in `secondary-container`, its label in `on-secondary-container` (the old ChipText). */
    @Test
    fun aMemberAtRestHasTheButtonsSizeAndColours() {
        var rest = Color.Unspecified
        var onRest = Color.Unspecified
        var light = Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                rest = MaterialTheme.colorScheme.secondaryContainer
                onRest = MaterialTheme.colorScheme.onSecondaryContainer
                light = MaterialTheme.colorScheme.inverseSurface
                ButtonGroup(listOf(GroupButton(R.drawable.ic_quality, "1080p60", "Quality", Modifier.testTag("b")) {}))
            }
        }
        compose.onNodeWithTag("b").assertHeightIsEqualTo(80.px)
        val image = compose.onNodeWithTag("b").captureToImage().toPixelMap()
        assertEquals(rest, image[20, image.height / 2])
        val out = mutableListOf<TextLayoutResult>()
        val _ = compose.onNodeWithText("1080p60").fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!(out)
        assertEquals(onRest, out.single().layoutInput.style.color)
        assertEquals(12f, out.single().layoutInput.style.fontSize.value, 0f)
    }

    /**
     * "Ukryj czat", "1080p60" and the info button in the narrowest room the group gets in the player: beside the widest chat
     * column (576 px) the video is 1344 px wide and the group lies between its 56 px margins, 1232 px. Whichever member has
     * focus, the members stay apart and inside the group and no label is cut.
     */
    @Test
    fun aLongPolishLabelDoesNotOverlap() {
        val requests = List(3) { FocusRequester() }
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                Box(Modifier.width(1232.px)) {
                    ButtonGroup(
                        listOf(
                            GroupButton(R.drawable.ic_chat, "Ukryj czat", "Chat", Modifier.focusRequester(requests[0]).testTag("a")) {},
                            GroupButton(R.drawable.ic_quality, "1080p60", "Quality", Modifier.focusRequester(requests[1]).testTag("b")) {},
                            GroupButton(R.drawable.ic_info, null, "Info", Modifier.focusRequester(requests[2]).testTag("c")) {},
                        ),
                        Modifier.testTag("group").align(Alignment.CenterEnd),
                    )
                }
            }
        }
        fun assertFits(state: String) {
            val group = compose.onNodeWithTag("group").fetchSemanticsNode().boundsInRoot
            val bounds = listOf("a", "b", "c").map { compose.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot }
            bounds.zipWithNext().forEach { (left, right) -> assertTrue("$state: $left vs $right", left.right <= right.left) }
            bounds.forEach { assertTrue("$state: $it in $group", it.left >= group.left && it.right <= group.right) }
            listOf("Ukryj czat", "1080p60").forEach { label ->
                val out = mutableListOf<TextLayoutResult>()
                val _ = compose.onNodeWithText(label).fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!(out)
                assertEquals("$state: $label is on one line", 1, out.single().lineCount)
                val laid = out.single()
                assertEquals("$state: $label is shown whole", label.length, laid.getLineEnd(0, visibleEnd = true))
                assertFalse("$state: $label is cut", laid.didOverflowHeight || laid.size.width > laid.layoutInput.constraints.maxWidth)
            }
        }
        assertFits("at rest")
        requests.forEachIndexed { index, request ->
            compose.runOnIdle { request.requestFocus() }
            compose.waitForIdle()
            assertFits("focus on ${"abc"[index]}")
        }
    }

    @Test
    fun itsButtonsAnswer() {
        show()
        compose.onNodeWithText("1080p60").performClick()
        assertEquals("b", pressed)
    }

    /** Highlighted, a member is drawn light with no focus anywhere in its group: the remote's OK presses it from elsewhere (the raid card's Stay here). */
    @Test
    fun aHighlightedMemberIsLightWithoutTheFocus() {
        var rest = Color.Unspecified
        var light = Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                rest = MaterialTheme.colorScheme.secondaryContainer
                light = MaterialTheme.colorScheme.inverseSurface
                Column {
                    ButtonGroup(listOf(GroupButton(null, "Stay here", "Stay here", Modifier.testTag("lit"), highlighted = true) {}))
                    ButtonGroup(listOf(GroupButton(null, "Stay here", "Stay here", Modifier.testTag("rest")) {}))
                }
            }
        }
        fun colour(tag: String) = compose.onNodeWithTag(tag).captureToImage().toPixelMap().let { it[20, it.height / 2] }
        assertEquals(light, colour("lit"))
        assertEquals(rest, colour("rest"))
    }

    /** A member as wide as its row keeps its label in the middle, as a lone button does. */
    @Test
    fun aMemberAcrossTheRowHasItsLabelInTheMiddle() {
        compose.setContent {
            XtraTvTheme {
                Box(Modifier.width(376.px)) {
                    ButtonGroup(listOf(GroupButton(null, "Stay here", "Stay here", Modifier.fillMaxWidth().testTag("wide")) {}), Modifier.fillMaxWidth())
                }
            }
        }
        val button = compose.onNodeWithTag("wide").fetchSemanticsNode().boundsInRoot
        val label = compose.onNodeWithText("Stay here", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(376f, button.width, 1f)
        assertEquals(button.center.x, label.center.x, 1f)
    }

    /** Pause, the first member, is round on the outside only: 80 px on the start corners, the inside 16 px on the end ones (a px is half a dp). */
    @Test
    fun theFirstMemberIsRoundOnTheOutsideOnly() {
        val shape = groupShape(first = true, last = false, outside = 80f, round = 0f, inside = 16f) as RoundedCornerShape
        val size = Size(1000f, 1000f)
        val density = Density(1f)
        val corners = listOf(shape.topStart, shape.bottomStart, shape.topEnd, shape.bottomEnd).map { it.toPx(size, density) }
        assertEquals(listOf(40f, 40f, 8f, 8f), corners)
    }
}
