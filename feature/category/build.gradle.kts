plugins {
    id("xtratv.android.feature")
}

dependencies {
    implementation(project(":core:twitch"))
    implementation(project(":core:settings"))
    implementation(project(":core:player"))
    implementation(libs.coil.compose)
}
