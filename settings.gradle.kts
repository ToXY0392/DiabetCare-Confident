pluginManagement {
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

rootProject.name = "DiabetCareConfident"

include(
    ":app",
    ":core:model",
    ":core:data",
    ":core:security",
    ":feature:cgm-bridge",
    ":feature:pdm-scan",
    ":feature:meal",
    ":feature:dose",
    ":feature:context",
    ":feature:assistant",
    ":feature:llm",
    ":feature:charts",
)
