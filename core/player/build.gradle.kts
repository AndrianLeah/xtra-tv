plugins {
    id("xtratv.android.library")
}

dependencies {
    api(project(":core:adblock"))
    api(project(":core:model"))
    api(libs.media3.exoplayer)
    api(libs.okhttp)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.session)
    implementation(libs.coroutines.android)
    implementation(libs.datastore.preferences)
    testImplementation(project(":core:settings"))
    testImplementation(libs.coroutines.test)
}
