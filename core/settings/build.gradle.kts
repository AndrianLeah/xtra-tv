plugins {
    id("xtratv.android.library")
    id("xtratv.android.compose")
}

dependencies {
    api(project(":core:designsystem"))
    api(libs.datastore.preferences)
    api(libs.coroutines.core)
    debugImplementation(libs.compose.ui.test.manifest)
}
