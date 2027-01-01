// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral {
            // Only on the plugin portal, below: not asked for here, where a CI run may be over the rate limit.
            content { excludeGroup("com.mikepenz.aboutlibraries.plugin") }
        }
        // Only the toolchain resolver, module-graph-assert, the CycloneDX plugin and the AboutLibraries plugin come from
        // the plugin portal. Everything else is on Maven Central or Google.
        gradlePluginPortal {
            content {
                includeGroupByRegex("org\\.gradle\\.toolchains.*")
                includeGroup("com.jraska.module.graph.assertion")
                includeGroup("com.mikepenz.aboutlibraries.plugin")
                includeGroup("org.cyclonedx")
            }
        }
    }
}

plugins {
    // Lets Gradle download the JDK 25 toolchain when the machine doesn't have one (ADR-0005).
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
    versionCatalogs {
        // This app's own libraries, which Renovate updates (ADR-0029).
        create("appLibs") {
            from(files("gradle/app.versions.toml"))
        }
    }
}

rootProject.name = "AniKanso"

include(":app:shared")
include(":app:android")
include(":app:desktop")

// Generates the Android app's baseline and startup profiles on a device (ADR-0034).
include(":baselineprofile")

// The source rules (Konsist). The Layer rules over the module graph are in the root project (ADR-0036).
include(":architecture-tests")

include(":core:common")
include(":core:database")
include(":core:datastore")
include(":core:designsystem")
include(":core:model")
include(":core:navigation")
include(":core:network")
include(":core:resources")
include(":core:sample")
include(":core:testing")
include(":core:ui")

include(":features:auth:api")
include(":features:auth:domain")
include(":features:auth:data")
include(":features:auth:presentation")
include(":features:auth:testing")

include(":features:settings:api")
include(":features:settings:domain")
include(":features:settings:data")
include(":features:settings:presentation")
include(":features:settings:testing")

include(":features:discover:api")
include(":features:discover:domain")
include(":features:discover:data")
include(":features:discover:presentation")

include(":features:profile:api")
include(":features:profile:domain")
include(":features:profile:data")
include(":features:profile:presentation")
include(":features:profile:testing")

include(":features:library:api")
include(":features:library:domain")
include(":features:library:data")
include(":features:library:presentation")
include(":features:library:testing")

include(":features:home:api")
include(":features:home:domain")
include(":features:home:data")
include(":features:home:presentation")

include(":features:media:api")
include(":features:media:domain")
include(":features:media:data")
include(":features:media:presentation")

include(":features:credits:api")
include(":features:credits:domain")
include(":features:credits:data")
include(":features:credits:presentation")

include(":features:notifications:api")
include(":features:notifications:domain")
include(":features:notifications:data")
include(":features:notifications:presentation")
include(":features:notifications:testing")
