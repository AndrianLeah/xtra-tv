plugins {
    id("xtratv.android.library")
}

// The words that make a report's link short: the same file the site's page unpacks it with.
android.sourceSets.named("main") { assets.srcDir(rootProject.file("site/report/words")) }

dependencies {
    api(libs.coroutines.core)
    implementation(project(":core:model"))
}
