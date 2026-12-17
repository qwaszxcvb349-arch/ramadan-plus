pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "RamadanPlus"
include(":app")
include(":webapp")
include(":twa")
include(":core:design")
include(":core:experiment")
include(":core:model")
include(":core:quran")
include(":core:points")
include(":core:prayer")
include(":core:recitation")
include(":core:selfheal")
