package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every grid's skeleton draws the same two rows of placeholders, each tagged, however many columns its grid has. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class GridSkeletonTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun streamSkeletonDrawsTwoRowsOfTaggedPlaceholders() {
        compose.setContent { XtraTvTheme { StreamGridSkeleton(top = 0.dp) } }
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(8)
    }

    @Test
    fun cardSkeletonDrawsEight() {
        compose.setContent { XtraTvTheme { CardGridSkeleton(top = 0.dp) } }
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(8)
    }

    @Test
    fun tileSkeletonDrawsFourteen() {
        compose.setContent { XtraTvTheme { TileGridSkeleton(top = 0.dp) } }
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(14)
    }

    @Test
    fun categorySkeletonDrawsSixteen() {
        compose.setContent { XtraTvTheme { CategoryGridSkeleton(top = 0.dp) } }
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(16)
    }
}
