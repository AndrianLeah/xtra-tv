package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** A count takes the form its language has for it: "1 viewer", and for a count written short the form of that. */
@RunWith(RobolectricTestRunner::class)
class CountsTest {
    @get:Rule val compose = createComposeRule()

    private fun show(vararg counts: Pair<Int, Int>) = compose.setContent {
        XtraTvTheme { counts.forEach { (plural, count) -> Text(countText(plural, count)) } }
    }

    @Test
    fun oneIsSingular() {
        show(R.plurals.designsystem_viewers to 1, R.plurals.designsystem_views to 1, R.plurals.designsystem_views to 2, R.plurals.designsystem_viewers to 4_200)
        compose.onNodeWithText("1 viewer").assertExists()
        compose.onNodeWithText("1 view").assertExists()
        compose.onNodeWithText("2 views").assertExists()
        compose.onNodeWithText("4.2K viewers").assertExists()
    }

    /** French says "de" after a number of millions, and not after one of thousands. */
    @Test
    fun aMillionInFrenchTakesItsOwnForm() {
        RuntimeEnvironment.setQualifiers("+fr")
        show(R.plurals.designsystem_views to 1_250_000, R.plurals.designsystem_views to 4_200)
        compose.onNodeWithText("1,3M de vues").assertExists()
        compose.onNodeWithText("4,2K vues").assertExists()
    }

    /** The Shield's Android: its plural rules have no form for a million. */
    @Test
    @Config(sdk = [30])
    fun aMillionInFrenchOnAndroid11ReadsLikeThousands() {
        RuntimeEnvironment.setQualifiers("+fr")
        show(R.plurals.designsystem_views to 1_250_000)
        compose.onNodeWithText("1,3M vues").assertExists()
    }

    @Test
    fun aShortCountHasTheQuantityOfWhatItIsWrittenIn() {
        assertEquals(listOf(0, 1, 999, 1_000, 1_000), listOf(0, 1, 999, 1_001, 999_949).map(::shortQuantity))
        assertEquals("written 1M", listOf(1_000_000, 1_000_000, 1_000_000), listOf(999_950, 999_999, 2_000_001).map(::shortQuantity))
    }
}
