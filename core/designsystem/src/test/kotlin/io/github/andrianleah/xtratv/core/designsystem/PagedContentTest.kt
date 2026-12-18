package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A list's state shows one slot: loading, ready with its items and what follows them, empty or unreachable. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PagedContentTest {
    @get:Rule val compose = createComposeRule()

    private fun show(state: Paged<Int>, readyWith: MutableList<Pair<List<Int>, More>> = mutableListOf()) {
        compose.setContent {
            PagedContent(
                state,
                loading = { Text("loading") },
                empty = { Text("empty") },
                unreachable = { Text("unreachable") },
                ready = { items, more -> readyWith += items to more; Text("ready") },
            )
        }
    }

    private fun onlyShows(slot: String) {
        listOf("loading", "ready", "empty", "unreachable").forEach { name ->
            if (name == slot) compose.onNodeWithText(name).assertExists() else compose.onNodeWithText(name).assertDoesNotExist()
        }
    }

    @Test
    fun loadingShowsOnlyItsSlot() {
        show(Paged.Loading)
        onlyShows("loading")
    }

    @Test
    fun readyShowsOnlyItsSlotWithTheItemsAndWhatFollows() {
        val got = mutableListOf<Pair<List<Int>, More>>()
        show(Paged.Ready(listOf(1, 2), More.Idle), got)
        onlyShows("ready")
        assertEquals(listOf(listOf(1, 2) to More.Idle), got.distinct())
    }

    @Test
    fun emptyShowsOnlyItsSlot() {
        show(Paged.Empty)
        onlyShows("empty")
    }

    @Test
    fun unreachableShowsOnlyItsSlot() {
        show(Paged.Unreachable)
        onlyShows("unreachable")
    }
}
