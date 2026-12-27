plugins {
    id("xtratv.android.library")
    id("xtratv.android.compose")
}

// What the tests of the Android modules share. Only a test configuration may depend on it (`ModuleRules`).
dependencies {
    api(project(":core:model"))
    api(project(":core:report"))
    api(platform(libs.compose.bom))
    api(libs.compose.ui.test.junit4)
    api(libs.coroutines.test)
    api(libs.junit)
    implementation(libs.zxing.core)
}
