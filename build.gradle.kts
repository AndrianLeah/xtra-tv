// Plugin versions live here once; module builds come from the convention plugins in build-logic/.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}

// The tests of build-logic, an included build, run with `test` only when the root asks for them.
tasks.register("test") {
    dependsOn(gradle.includedBuild("build-logic").task(":convention:test"))
}
