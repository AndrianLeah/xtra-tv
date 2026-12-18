plugins {
    id("xtratv.android.library")
    id("xtratv.android.compose")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.navigation.compose)
    api(libs.lifecycle.viewmodel.savedstate)
    api(libs.serialization.json)
    api(project(":core:model"))
}
