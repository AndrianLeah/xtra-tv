// The report of a crash, or of any other problem, as a code for a phone: before all else after a crash, and from Settings.
plugins {
    id("xtratv.android.feature")
}

dependencies {
    implementation(project(":core:report"))
    implementation(project(":core:settings"))
}
