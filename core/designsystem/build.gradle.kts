plugins {
    id("xtratv.android.library")
    id("xtratv.android.compose")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:navigation"))
    implementation(libs.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
