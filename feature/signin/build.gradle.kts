plugins {
    id("xtratv.android.feature")
}

dependencies {
    implementation(project(":core:twitch"))
    implementation(project(":core:settings"))
    implementation(project(":core:accounts"))
    implementation(libs.coil.compose)
    implementation(libs.zxing.core)
}
