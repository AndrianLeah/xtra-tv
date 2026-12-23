import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

/**
 * The module rules, checked on every build: dependencies point downwards only (`app` → `feature:*` → `core:*`),
 * features never depend on each other, and `core:model` depends on no other module. A feature that needs another's
 * screen navigates to a route in `core:navigation`.
 */
internal fun Project.enforceModuleRules() {
    afterEvaluate {
        val targets = configurations.flatMap { configuration ->
            configuration.dependencies.withType(ProjectDependency::class.java).map { it.path }
        }.distinct()
        val forbidden = forbiddenDependencies(path, targets)
        if (forbidden.isNotEmpty()) {
            throw GradleException(
                "$path must not depend on ${forbidden.joinToString()}: modules depend downwards only " +
                    "(app → feature:* → core:*), features never on each other and core:model on nothing.",
            )
        }
    }
}

/** The modules among [targets] that [module] must not depend on. */
internal fun forbiddenDependencies(module: String, targets: List<String>): List<String> = targets.filter { target ->
    target != module && (module == ":core:model" || target == ":app" || target.startsWith(":feature:"))
}
