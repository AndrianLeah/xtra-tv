package io.github.andrianleah.xtratv.shell

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private fun Color.hex() = "%06X".format(toArgb() and 0xFFFFFF)

/** Every screen is on Material's scheme, so the shell must put the app's on it: without it they read Material's baseline (a white page). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ShellThemeTest {
    @get:Rule val compose = createComposeRule()

    private object Reading : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            composable<FollowingRoute> {
                val colors = MaterialTheme.colorScheme
                Text("${colors.background.hex()} ${colors.surfaceContainerLow.hex()}")
            }
        }
    }

    @Test
    fun theShellsScreensSeeTheAppsScheme() {
        compose.setContent { Shell(setOf(Reading), start = FollowingRoute) }
        compose.onNodeWithText("000000 141416").assertExists()
    }
}
