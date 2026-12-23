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
}
