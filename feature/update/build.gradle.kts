plugins {
    id("xtratv.android.feature")
}

dependencies {
    implementation(project(":core:update"))
    implementation(project(":core:settings"))
    implementation(project(":core:report"))
}
