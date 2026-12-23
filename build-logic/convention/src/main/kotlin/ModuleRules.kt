import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

/**
 * The module rules, checked on every build: dependencies point downwards only (`app` → `feature:*` → `core:*`),
 * features never depend on each other, `core:model` depends on no other module, and `core:testing` is for tests alone. A
 * feature that needs another's screen navigates to a route in `core:navigation`.
 */
internal fun Project.enforceModuleRules() {
    afterEvaluate {
        val byConfiguration = configurations.associate { configuration ->
            configuration.name to configuration.dependencies.withType(ProjectDependency::class.java).map { it.path }
        }
        val shipping = configurationsShippingTests(byConfiguration)
        if (shipping.isNotEmpty()) throw GradleException("$path has $TESTING in ${shipping.joinToString()}: only a test configuration may.")
        val targets = byConfiguration.values.flatten().distinct()
        val forbidden = forbiddenDependencies(path, targets)
        if (forbidden.isNotEmpty()) {
            throw GradleException(
                "$path must not depend on ${forbidden.joinToString()}: modules depend downwards only " +
                    "(app → feature:* → core:*), features never on each other and core:model on nothing.",
            )
        }
    }
}

/** What the tests of the Android modules share. */
internal const val TESTING = ":core:testing"

/** The configurations, among the module's with the modules each depends on, that would ship [TESTING] in the app. */
internal fun configurationsShippingTests(byConfiguration: Map<String, List<String>>): List<String> =
    byConfiguration.filter { (name, targets) -> TESTING in targets && !name.startsWith("test") && "Test" !in name }.keys.toList()

/** The modules among [targets] that [module] must not depend on. */
internal fun forbiddenDependencies(module: String, targets: List<String>): List<String> = targets.filter { target ->
    target != module && (module == ":core:model" || target == ":app" || (module != ":app" && target.startsWith(":feature:")))
}
