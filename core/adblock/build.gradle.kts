plugins {
    id("xtratv.android.library")
}

dependencies {
    api(libs.media3.exoplayer.hls)
    implementation(libs.coroutines.android)
    testImplementation(libs.coroutines.test)
}
