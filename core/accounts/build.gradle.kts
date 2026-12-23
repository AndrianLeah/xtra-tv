plugins {
    id("xtratv.android.library")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core:model"))
    api(project(":core:twitch"))
    api(libs.coroutines.core)
    implementation(libs.core.ktx)
    implementation(libs.serialization.json)
    testImplementation(libs.coroutines.test)
}
