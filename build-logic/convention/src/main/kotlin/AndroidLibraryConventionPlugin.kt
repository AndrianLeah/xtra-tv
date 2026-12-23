import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        extensions.configure<LibraryExtension> {
            namespace = xtraTvNamespace()
            compileSdk {
                version = release(XtraTvBuild.COMPILE_SDK) { minorApiLevel = XtraTvBuild.COMPILE_SDK_MINOR }
            }
            defaultConfig {
                minSdk = XtraTvBuild.MIN_SDK
            }
            testOptions.unitTests.isIncludeAndroidResources = true
        }
        configureKotlin()
        enforceModuleRules()
        dependencies {
            add("testImplementation", libs.findLibrary("junit").get())
            add("testImplementation", libs.findLibrary("robolectric").get())
            add("testImplementation", libs.findLibrary("androidx-test-core").get())
            if (path != TESTING) add("testImplementation", project(TESTING))
        }
    }
}
