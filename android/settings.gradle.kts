rootProject.name = "hannun"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

// Lightweight hexagonal layout (see IMPLEMENTATION-DESIGN.md chapter 2):
//   :core:domain          pure Kotlin - model, rules, use cases, ports (interfaces)
//   :core:testing         fakes and builders implementing the domain ports
//   :architecture-tests   executable architecture rules (Konsist)
// Android modules (:core:data, :core:designsystem, :feature:*, :app) are added by later phases.
include(":core:domain", ":core:testing", ":architecture-tests")
