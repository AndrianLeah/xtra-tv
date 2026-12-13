plugins {
    id("xtratv.android.feature")
}

dependencies {
    implementation(project(":core:twitch"))
    implementation(libs.zxing.core)
}
