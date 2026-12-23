package io.github.andrianleah.xtratv.core.settings

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.navigation.Route
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SettingsListTest {
    @get:Rule val compose = createComposeRule()

    private enum class Size { Small, Medium, Large }

    private val emotes = SwitchSetting("chat.emotes", android.R.string.ok, default = true)
    private val size = enumChoice("chat.size", android.R.string.selectAll, Size.Small) {
        when (it) { Size.Small -> android.R.string.copy; Size.Medium -> android.R.string.cut; Size.Large -> android.R.string.paste }
    }
    private val store = MemorySettingsStore()
    private val noActions = object : ActionScope { override fun navigate(route: Route, clearBackStack: Boolean) = Unit }

    /** Key input from the first frame, as on a TV remote (tests otherwise start in touch mode, where rows cannot take focus). */
    private fun show() = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme { SettingsList(listOf(SettingItem.Switch(emotes), SettingItem.Choice(size)), store, noActions, compact = false) }
    }

    /** An action row that says it is not shown (Add person with the TV full) is not drawn. */
    @Test
    fun anActionNotShownIsNotDrawn() {
        compose.setContent {
            XtraTvTheme {
                SettingsList(
                    listOf(SettingItem.Action(android.R.string.copy, flowOf(null), shown = flowOf(false)) {}, SettingItem.Action(android.R.string.cut, flowOf(null)) {}),
                    store, noActions, compact = false,
                )
            }
        }
        compose.onNodeWithTag("action-0").assertDoesNotExist()
        compose.onNodeWithTag("action-1").assertExists()
    }

    @Test
    fun switchRowFlips() {
        show()
        compose.onNodeWithTag("setting-chat.emotes").performClick()
        compose.waitForIdle()
        assertEquals(false, runBlocking { store.flow(emotes).first() })
    }

    @Test
    fun choiceRowMovesToTheNextValueAndWraps() {
        show()
        compose.onNodeWithText("Copy").assertExists()
        compose.onNodeWithTag("setting-chat.size").performClick()
        compose.onNodeWithText("Cut").assertExists()
        compose.onNodeWithTag("setting-chat.size").performClick()
        compose.onNodeWithText("Paste").assertExists()
        compose.onNodeWithTag("setting-chat.size").performClick()
        compose.onNodeWithText("Copy").assertExists()
        assertEquals(Size.Small, runBlocking { store.flow(size).first() })
    }

    /** A store whose saves wait for [release], like DataStore writing while the next OK comes in. */
    private class SlowStore : SettingsStore {
        val inner = MemorySettingsStore()
        val release = CompletableDeferred<Unit>()
        override fun <T> flow(setting: Setting<T>) = inner.flow(setting)
        override suspend fun <T> set(setting: Setting<T>, value: T) {
            release.await()
            inner.set(setting, value)
        }
    }

    /** OK pressed faster than the store saves: each press moves on from the last one, and the last value is saved. */
    @Test
    fun fastPressesKeepTheLastValue() {
        val slow = SlowStore()
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { SettingsList(listOf(SettingItem.Choice(size)), slow, noActions, compact = false) }
        }
        compose.onNodeWithTag("setting-chat.size").requestFocus()
        repeat(5) { compose.onNodeWithTag("setting-chat.size").performKeyInput { pressKey(Key.DirectionCenter) } }
        compose.onNodeWithText("Paste").assertExists()
        slow.release.complete(Unit)
        compose.waitForIdle()
        assertEquals(Size.Large, runBlocking { slow.inner.flow(size).first() })
    }

    private fun showOptions() = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            SettingsList(
                listOf(SettingItem.Options(size) { if (it == Size.Small) android.R.string.cancel else null }, SettingItem.Switch(emotes)),
                store, noActions, compact = false,
            )
        }
    }

    /** Mockup "Settings — Language": every option a row, a check on the chosen one. */
    @Test
    fun optionsAreRowsWithACheckOnTheChosenOne() {
        showOptions()
        compose.onNodeWithTag("option-chat.size-Small").assertIsSelected()
        compose.onNodeWithTag("option-chat.size-Medium").assertIsNotSelected()
        compose.onNodeWithTag("option-chat.size-Large").assertIsNotSelected()
        compose.onNodeWithText("Cancel").assertExists()
        compose.onNodeWithTag("setting-chat.emotes").assertExists()
    }

    @Test
    fun okOnAnOptionChoosesItAndKeepsTheFocus() {
        showOptions()
        compose.onNodeWithTag("option-chat.size-Large").requestFocus()
        compose.onNodeWithTag("option-chat.size-Large").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals(Size.Large, runBlocking { store.flow(size).first() })
        compose.onNodeWithTag("option-chat.size-Large").assertIsSelected()
        compose.onNodeWithTag("option-chat.size-Large").assertIsFocused()
        compose.onNodeWithTag("option-chat.size-Small").assertIsNotSelected()
    }

    /** A group's heading is read, not reached: the focus starts on its first row. */
    @Test
    fun aHeadingIsNotARow() {
        val first = FocusRequester()
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { SettingsList(listOf(SettingItem.Heading(android.R.string.search_go), SettingItem.Switch(emotes)), store, noActions, compact = false, firstFocus = first) }
            LaunchedEffect(Unit) { first.requestFocus() }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Search").assertExists()
        compose.onNodeWithTag("setting-chat.emotes").assertIsFocused()
    }

    /** The settings keep their chevron after a value; a switch has none. */
    @Test
    fun aChoiceRowHasAChevronAndASwitchRowDoesNot() {
        show()
        compose.onAllNodesWithTag("row-chevron", useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodesWithTag("switch-track", useUnmergedTree = true).assertCountEquals(1)
    }

    /** In the player's panel the value goes under the title and there is no chevron. */
    @Test
    fun inThePanelNoChevron() {
        compose.setContent { XtraTvTheme { SettingsList(listOf(SettingItem.Choice(size)), store, noActions, compact = true) } }
        compose.onNodeWithText("Copy").assertExists()
        compose.onAllNodesWithTag("row-chevron", useUnmergedTree = true).assertCountEquals(0)
    }
}
