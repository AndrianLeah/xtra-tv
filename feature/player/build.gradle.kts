plugins {
    id("xtratv.android.feature")
}

dependencies {
    implementation(project(":core:twitch"))
    implementation(project(":core:player"))
    implementation(libs.media3.ui)
}
