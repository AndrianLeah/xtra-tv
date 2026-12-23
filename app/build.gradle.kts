plugins {
    id("xtratv.android.application")
    id("xtratv.android.compose")
    id("xtratv.hilt")
}

// The release tag gives the version (-Pxtratv.version=0.4.0 from tag v0.4.0); local builds are 0.1.0.
val xtraVersion = providers.gradleProperty("xtratv.version").getOrElse("0.1.0")
val releaseKey = releaseKey(providers, rootProject.layout.projectDirectory.file("signing.properties"))

android {
    defaultConfig {
        applicationId = "io.github.andrianleah.xtratv"
        versionCode = versionCodeOf(xtraVersion)
        versionName = xtraVersion
    }
    signingConfigs {
        if (releaseKey != null) {
            create("release") {
                storeFile = releaseKey.store
                storePassword = releaseKey.password
                keyAlias = releaseKey.alias
                keyPassword = releaseKey.password
            }
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (releaseKey != null) {
                signingConfigs.getByName("release")
            } else {
                logger.warn("Xtra TV release signed with the debug key: not for publishing (no XTRATV_KEYSTORE or signing.properties)")
                signingConfigs.getByName("debug")
            }
        }
    }
}

dependencies {
    implementation(project(":core:network"))
    implementation(project(":core:twitch"))
    implementation(project(":core:player"))
    implementation(project(":core:navigation"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:signin"))
    implementation(project(":feature:following"))
    implementation(project(":feature:browse"))
    implementation(project(":feature:channel"))
    implementation(project(":feature:category"))
    implementation(project(":feature:update"))
    implementation(project(":feature:player"))
    implementation(project(":feature:search"))
    implementation(project(":feature:settings"))
    implementation(project(":core:chat"))
    implementation(project(":core:settings"))
    implementation(project(":core:update"))
    implementation(project(":core:accounts"))
    implementation(project(":core:watch"))
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.coil.network.okhttp)
    implementation(libs.core.ktx)
    implementation(libs.emoji2)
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
