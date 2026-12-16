import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/** Values every module shares. */
internal object XtraTvBuild {
    const val COMPILE_SDK = 37
    /** Compose 1.13 needs 37.1 to compile against. */
    const val COMPILE_SDK_MINOR = 1
    const val TARGET_SDK = 37
    const val MIN_SDK = 26
    const val JVM = 21
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.configureKotlin() {
    extensions.configure<KotlinProjectExtension> {
        jvmToolchain(XtraTvBuild.JVM)
    }
    // A warning fails the build, so a new Kotlin or library version is dealt with when it arrives, not left to pile up.
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions.allWarningsAsErrors.set(true)
    }
}

/**
 * The module rules, checked on every build: dependencies point downwards only (`app` → `feature:*` → `core:*`), and
 * features never depend on each other. A feature that needs another's screen navigates to a route in `core:navigation`.
 */
internal fun Project.enforceModuleRules() {
    afterEvaluate {
        val forbidden = configurations.flatMap { configuration ->
            configuration.dependencies.withType(ProjectDependency::class.java).map { it.path }
        }.distinct().filter { target ->
            target == ":app" || (target.startsWith(":feature:") && target != path)
        }
        if (forbidden.isNotEmpty()) {
            throw GradleException(
                "$path must not depend on ${forbidden.joinToString()}: modules depend downwards only " +
                    "(app → feature:* → core:*) and features never on each other.",
            )
        }
    }
}

/** Namespace from the module path: `:core:twitch` → `io.github.andrianleah.xtratv.core.twitch`. */
internal fun Project.xtraTvNamespace(): String =
    "io.github.andrianleah.xtratv" + path.replace(':', '.').let { if (it == ".app") "" else it }
