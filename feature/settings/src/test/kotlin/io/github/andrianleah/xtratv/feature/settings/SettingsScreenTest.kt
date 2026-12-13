package io.github.andrianleah.xtratv.feature.settings

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.SwitchSetting
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    private val noActions = object : ActionScope { override fun navigate(route: Any, clearBackStack: Boolean) = Unit }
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

    /** Spec, Verification → Modularity: a section nobody told the screen about shows up and opens. */
    @Test
    fun aNewSectionNeedsNoScreenChange() {
        show(listOf(section("chat", 0, "chat.emotes"), section("test", 5, "test.switch")))
        compose.onNodeWithTag("section-test").requestFocus()
        compose.waitForIdle()
        compose.onNodeWithTag("setting-test.switch").assertExists()
    }
}
