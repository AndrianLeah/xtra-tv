pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "xtra-tv"
include(":app", ":core:model", ":core:network", ":core:twitch", ":core:adblock", ":core:player")
include(":core:report", ":core:navigation", ":core:designsystem", ":core:chat", ":core:settings", ":core:update", ":core:accounts", ":core:watch", ":core:testing")
include(":feature:signin", ":feature:following", ":feature:player", ":feature:search", ":feature:settings", ":feature:browse", ":feature:channel", ":feature:update", ":feature:category", ":feature:report")
