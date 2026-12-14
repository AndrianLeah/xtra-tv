plugins {
    id("xtratv.android.application")
    id("xtratv.android.compose")
    id("xtratv.hilt")
}

android {
    defaultConfig {
        applicationId = "io.github.andrianleah.xtratv"
        versionCode = 1
        versionName = "0.1.0"
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
    }
}

dependencies {
    implementation(project(":core:twitch"))
    implementation(project(":core:player"))
    implementation(project(":core:navigation"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:signin"))
    implementation(project(":feature:following"))
    implementation(project(":feature:browse"))
    implementation(project(":feature:channel"))
    implementation(project(":feature:update"))
    implementation(project(":feature:player"))
    implementation(project(":feature:search"))
    implementation(project(":feature:settings"))
    implementation(project(":core:chat"))
    implementation(project(":core:settings"))
    implementation(project(":core:update"))
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.coil.network.okhttp)
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.media3.ui)
    implementation(libs.coroutines.android)

    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.coroutines.test)
}
