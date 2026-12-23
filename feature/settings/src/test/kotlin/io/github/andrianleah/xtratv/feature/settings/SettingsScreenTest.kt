package io.github.andrianleah.xtratv.feature.settings

import io.github.andrianleah.xtratv.core.settings.SectionShape
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.SwitchSetting
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    private val noActions = object : ActionScope { override fun navigate(route: Route, clearBackStack: Boolean) = Unit }
    private fun section(id: String, order: Int, vararg keys: String) = SettingsSection(
        id, android.R.string.copy, DesignR.drawable.ic_settings, order, keys.map { SettingItem.Switch(SwitchSetting(it, android.R.string.ok, true)) },
    )

    /** Key input from the first frame, as on a TV remote. */
    private fun show(sections: List<SettingsSection>) = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme { SettingsContent(sections, MemorySettingsStore(), noActions) }
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun sectionsFollowTheirOrder() {
        show(listOf(section("c", 2), section("a", 0), section("b", 1)))
        assertTrue(top("section-a") < top("section-b"))
        assertTrue(top("section-b") < top("section-c"))
    }

    @Test
    fun firstSectionIsOpenWithFocusOnIt() {
        show(listOf(section("chat", 0, "chat.emotes"), section("account", 10, "account.x")))
        compose.waitForIdle()
        compose.onNodeWithTag("section-chat").assertIsFocused()
        compose.onNodeWithTag("setting-chat.emotes").assertExists()
        compose.onNodeWithTag("setting-account.x").assertDoesNotExist()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun focused() = compose.onNode(isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.TestTag)

    @Test
    fun rightEntersTheRowsOnTheFirst() {
        show(listOf(section("chat", 0, "chat.0", "chat.1")))
        compose.waitForIdle()
        press(Key.DirectionRight)
        assertEquals("setting-chat.0", focused())
    }

    /** Down a long section, back to its name, and in again: the first row is no longer there to take the focus. */
    @Test
    fun rightEntersTheRowsAgainAfterScrolling() {
        show(listOf(section("chat", 0, *Array(24) { "chat.$it" })))
        compose.waitForIdle()
        press(Key.DirectionRight)
        repeat(20) { press(Key.DirectionDown) }
        assertEquals("setting-chat.20", focused())
        press(Key.DirectionLeft)
        assertEquals("section-chat", focused())
        press(Key.DirectionRight)
        assertTrue("on ${focused()}", focused().orEmpty().startsWith("setting-"))
    }

    /** A section that says nothing of its look has the accent and Cookie4, as Chat does. */
    @Test
    fun aSectionsLookDefaultsToTheAccent() {
        val plain = section("chat", 0)
        assertEquals(null to SectionShape.Cookie4, plain.colour to plain.shape)
    }

    /** A screen reader is told which section is open, which only its colour shows. */
    @Test
    fun theOpenSectionSaysItIsSelected() {
        show(listOf(section("chat", 0, "chat.emotes"), section("account", 10, "account.x")))
        compose.waitForIdle()
        compose.onNodeWithTag("section-chat").assertIsSelected()
        compose.onNodeWithTag("section-account").assertIsNotSelected()
    }

    /** Spec, Verification → Modularity: a section nobody told the screen about shows up and opens. */
    @Test
    fun aNewSectionNeedsNoScreenChange() {
        show(listOf(section("chat", 0, "chat.emotes"), section("test", 5, "test.switch")))
        compose.onNodeWithTag("section-test").requestFocus()
        compose.waitForIdle()
        compose.onNodeWithTag("setting-test.switch").assertExists()
    }

    /** The question covers the page; whatever the answer, the row that asked has the focus again, not the page's first. */
    @Test
    fun theRowThatAskedHasTheFocusAgain() {
        val ask = SettingItem.Action(android.R.string.cut, flowOf(null)) { val _ = confirm("Sign out Andrian?", "Body", "Sign out") }
        val rows = listOf("chat.0", "chat.1").map { SettingItem.Switch(SwitchSetting(it, android.R.string.ok, true)) }
        show(listOf(SettingsSection("chat", android.R.string.copy, DesignR.drawable.ic_settings, 0, rows + ask + rows.map { SettingItem.Switch(SwitchSetting(it.setting.key + "b", android.R.string.ok, true)) })))
        compose.waitForIdle()
        press(Key.DirectionRight)
        repeat(2) { press(Key.DirectionDown) }
        assertEquals("action-3", focused())
        press(Key.DirectionCenter)
        compose.onNodeWithText("Sign out Andrian?").assertExists()
        compose.onNodeWithText("Cancel").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithText("Sign out Andrian?").assertDoesNotExist()
        assertEquals("action-3", focused())
    }
}
