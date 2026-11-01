rootProject.name = "hannun"

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com.android.*")
                includeGroupByRegex("com.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com.android.*")
                includeGroupByRegex("com.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

// Lightweight hexagonal layout (see IMPLEMENTATION-DESIGN.md chapter 2):
//   :core:domain          pure Kotlin - model, rules, use cases, ports (interfaces)
//   :core:testing         fakes and builders implementing the domain ports
//   :architecture-tests   executable architecture rules (Konsist)
//   :app                  Android shell and composition root (adapters wired to ports)
// :core:data, :core:designsystem, :feature:* are added by later phases.
include(":core:domain", ":core:testing", ":architecture-tests", ":app")
include(":core:data")
include(":core:designsystem", ":feature:onboarding")
include(":feature:home")
include(":feature:learn")
include(":core:audio")
include(":feature:result")
include(":feature:settings")
include(":feature:challenge")
include(":feature:passport")
include(":feature:glance")
include(":feature:gallery")
include(":core:l10n")
include(":benchmark")
// Independent, opt-in OCR measurement APK. Never a dependency of :app.
if (providers.gradleProperty("hannun.ocrLab").orNull == "true") include(":ocr-lab")
