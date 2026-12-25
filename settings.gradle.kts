pluginManagement {
    repositories {
        // Explicit parentheses on google() are required for Dependabot's RepositoriesFinder regex (/\sgoogle\(/)
        google().mavenContent {
            includeGroupAndSubgroups("androidx")
            includeGroupAndSubgroups("com.android")
            includeGroupAndSubgroups("com.google")
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // Explicit parentheses on google() are required for Dependabot's RepositoriesFinder regex (/\sgoogle\(/)
        google().mavenContent {
            includeGroupAndSubgroups("androidx")
            includeGroupAndSubgroups("com.android")
            includeGroupAndSubgroups("com.google")
        }
        mavenCentral()
    }
}

rootProject.name = "AndroidAppTemplate"
include(":core")
include(":app")
