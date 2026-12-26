// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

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
        mavenCentral {
            // Only on the plugin portal, below: not asked for here, where a CI run may be over the rate limit.
            content { excludeGroup("com.mikepenz.aboutlibraries.plugin") }
        }
        // module-graph-assert, the CycloneDX plugin and the AboutLibraries plugin are published only there.
        gradlePluginPortal {
            content {
                includeGroup("com.jraska.module.graph.assertion")
                includeGroup("com.mikepenz.aboutlibraries.plugin")
                includeGroup("org.cyclonedx")
            }
        }
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
        create("appLibs") {
            from(files("../gradle/app.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"

include(":convention")
