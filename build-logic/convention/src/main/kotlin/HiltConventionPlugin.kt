import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** Hilt with KSP. Apply after the module's Android plugin. */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("com.google.dagger.hilt.android")
        dependencies {
            add("implementation", libs.findLibrary("hilt-android").get())
            add("ksp", libs.findLibrary("hilt-compiler").get())
            // Hilt reads Kotlin metadata with the kotlin-metadata-jvm it ships, which can be older
            // than the compiler ("Provided Metadata instance has version 2.5.0, while maximum
            // supported version is 2.4.0"). Kotlin's own version keeps the reader in step.
            add("ksp", libs.findLibrary("kotlin-metadata-jvm").get())
        }
    }
}
