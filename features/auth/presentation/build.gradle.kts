// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.presentation")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // What a failed request says.
            implementation(project(":core:resources"))
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
        }
        androidMain.dependencies {
            // Opens AniList's page in a Custom Tab (ADR-0069).
            implementation(appLibs.androidx.browser)
        }
    }
}
