import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        extensions.configure<ApplicationExtension> {
            namespace = xtraTvNamespace()
            compileSdk {
                version = release(XtraTvBuild.COMPILE_SDK) { minorApiLevel = XtraTvBuild.COMPILE_SDK_MINOR }
            }
            defaultConfig {
                minSdk = XtraTvBuild.MIN_SDK
                targetSdk = XtraTvBuild.TARGET_SDK
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            testOptions.unitTests.isIncludeAndroidResources = true
        }
        configureKotlin()
        dependencies {
            add("testImplementation", libs.findLibrary("junit").get())
        }
    }
}
