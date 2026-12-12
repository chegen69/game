pluginManagement {
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.google.devtools.ksp") {
                useModule("com.google.devtools.ksp:symbol-processing-gradle-plugin:${requested.version}")
            }
        }
    }
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Maven Central is blocked/rate-limited for Iranian networks; Aliyun's
        // public mirror is listed first so local builds succeed worldwide.
        maven("https://maven.aliyun.com/repository/public")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Maven Central is blocked/rate-limited for Iranian networks; Aliyun's
        // public mirror is listed first so local builds succeed worldwide.
        maven("https://maven.aliyun.com/repository/public")
        mavenCentral()
        // Note: When connecting Adivery, Cafe Bazaar (Poolakey), or Myket SDKs later,
        // add Maven/JitPack repositories here as documented in README_BUILD.md.
    }
}

rootProject.name = "AamozaNative"
include(":app")
