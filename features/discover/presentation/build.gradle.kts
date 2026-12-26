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
            // A tap on a title opens its details.
            implementation(project(":features:media:api"))
            // The list layout that a Chart is shown in.
            implementation(project(":features:settings:api"))
            implementation(libs.paging.compose)
        }
        commonTest.dependencies {
            implementation(project(":features:settings:testing"))
        }
    }
}
