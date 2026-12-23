// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.presentation")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The name of the "Retry" button.
            implementation(project(":core:resources"))
            // The list layout that a Chart is shown in.
            implementation(project(":features:settings:api"))
            implementation(libs.paging.compose)
        }
        commonTest.dependencies {
            implementation(project(":features:settings:testing"))
        }
    }
}
