plugins {
    id("xtratv.android.library")
    id("xtratv.android.compose")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:navigation"))
    implementation(libs.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.zxing.core)
    debugImplementation(libs.compose.ui.test.manifest)
}
