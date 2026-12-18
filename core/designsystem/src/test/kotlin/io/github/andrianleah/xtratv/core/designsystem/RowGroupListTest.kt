package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A list of rows in one group, as the channel's schedule: the first takes the focus, the rows know their place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class RowGroupListTest {
    @get:Rule val compose = createComposeRule()
    private val told = mutableListOf<String>()
    private var takeFocus by mutableStateOf(true)

    private fun show(takeFocus: Boolean = true) {
        this.takeFocus = takeFocus
        compose.setContent {
            TvKeys {
                XtraTvTheme {
                    RowGroupList(listOf("a", "b", "c"), key = { "r-$it" }, takeFocus = this.takeFocus, top = 0.px, tag = "rows") { item, first, last, modifier ->
                        told += "$item first=$first last=$last"
                        Box(modifier.height(80.dp).focusable())
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun theFirstRowTakesTheFocusWhenTakeFocus() {
        show()
        compose.onNodeWithTag("r-a").assertIsFocused()
    }

    @Test
    fun takesNoFocusWhileTakeFocusIsFalse() {
        show(takeFocus = false)
        compose.onNodeWithTag("r-a").assertIsNotFocused()
        compose.runOnIdle { takeFocus = true }
        compose.waitForIdle()
        compose.onNodeWithTag("r-a").assertIsFocused()
    }

    @Test
    fun tellsTheFirstAndLastRows() {
        show()
        assertEquals("a first=true last=false", told.first { it.startsWith("a") })
        assertEquals("b first=false last=false", told.first { it.startsWith("b") })
        assertEquals("c first=false last=true", told.first { it.startsWith("c") })
    }

    @Test
    fun tagsTheListAndItsRows() {
        show()
        compose.onNodeWithTag("rows").assertExists()
        listOf("r-a", "r-b", "r-c").forEach { compose.onNodeWithTag(it).assertExists() }
    }
}
