plugins {
    id("xtratv.android.library")
    id("xtratv.android.compose")
}

dependencies {
    api(project(":core:designsystem"))
    api(libs.datastore.preferences)
    api(libs.coroutines.core)
    testImplementation(libs.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
