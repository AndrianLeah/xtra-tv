import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** A `feature:*` module: an Android library with Compose and Hilt, wired to navigation and the design system. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("xtratv.android.library")
        pluginManager.apply("xtratv.android.compose")
        pluginManager.apply("xtratv.hilt")
        dependencies {
            add("implementation", project(":core:navigation"))
            add("implementation", project(":core:designsystem"))
            add("implementation", libs.findLibrary("hilt-lifecycle-viewmodel-compose").get())
            add("implementation", libs.findLibrary("lifecycle-viewmodel-compose").get())
            add("implementation", libs.findLibrary("lifecycle-runtime-compose").get())
            add("testImplementation", platform(libs.findLibrary("compose-bom").get()))
            add("testImplementation", libs.findLibrary("compose-ui-test-junit4").get())
            add("debugImplementation", libs.findLibrary("compose-ui-test-manifest").get())
            add("testImplementation", libs.findLibrary("coroutines-test").get())
        }
    }
}
