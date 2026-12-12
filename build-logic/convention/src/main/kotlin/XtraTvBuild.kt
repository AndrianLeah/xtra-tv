import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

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
}

/** Namespace from the module path: `:core:twitch` → `io.github.andrianleah.xtratv.core.twitch`. */
internal fun Project.xtraTvNamespace(): String =
    "io.github.andrianleah.xtratv" + path.replace(':', '.').let { if (it == ".app") "" else it }
