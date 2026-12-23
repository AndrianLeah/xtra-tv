plugins {
    id("xtratv.jvm.library")
}

dependencies {
    api(libs.okhttp)
    implementation(libs.coroutines.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.coroutines.test)
}
