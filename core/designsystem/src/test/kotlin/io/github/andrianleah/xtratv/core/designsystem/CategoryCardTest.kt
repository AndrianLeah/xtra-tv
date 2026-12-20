package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.xtratv.core.model.Category
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class CategoryCardTest {
    @get:Rule val compose = createComposeRule()

    /** A Japanese name is taller than its line height: it is laid out whole inside the card. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aJapaneseNameKeepsItsLineWhole() {
        compose.setContent { XtraTvTheme { CategoryCard(Category("Stardew", "スターデューバレー", null, 10), onClick = {}) } }
        compose.assertTextLinesAreWhole(compose.onNodeWithTag("category-Stardew"), "スターデューバレー")
    }
}
