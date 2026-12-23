import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleRulesTest {
    private val targets = listOf(":app", ":core:model", ":core:twitch", ":feature:player", ":feature:search")

    @Test
    fun coreModelDependsOnNoOtherModule() {
        assertEquals(
            listOf(":app", ":core:twitch", ":feature:player", ":feature:search"),
            forbiddenDependencies(":core:model", targets),
        )
    }

    @Test
    fun aCoreModuleDependsOnOtherCoreModulesOnly() {
        assertEquals(listOf(":app", ":feature:player", ":feature:search"), forbiddenDependencies(":core:watch", targets))
    }

    @Test
    fun aFeatureDependsOnNoOtherFeature() {
        // A module can name itself: Android's test configurations do.
        assertEquals(listOf(":app", ":feature:search"), forbiddenDependencies(":feature:player", targets))
    }

    @Test
    fun theAppDependsOnTheFeaturesToo() {
        assertEquals(emptyList<String>(), forbiddenDependencies(":app", targets))
    }

    @Test
    fun theSharedTestHelpersNeverShip() {
        val byConfiguration = mapOf(
            "implementation" to listOf(":core:model", ":core:testing"), "api" to listOf(":core:model"),
            "testImplementation" to listOf(":core:testing"), "testDebugImplementation" to listOf(":core:testing"), "debugAndroidTestImplementation" to listOf(":core:testing"),
        )
        assertEquals(listOf("implementation"), configurationsShippingTests(byConfiguration))
    }
}
