// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.presentation")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The names of the buttons that other Features have too, such as "Retry" and "Undo".
            implementation(project(":core:resources"))
            // Whether there is a Viewer, whose Library the lists show.
            implementation(project(":features:auth:api"))
            // A tap on a character opens their page.
            implementation(project(":features:credits:api"))
            // "Edit entry" and "Add to Planning".
            implementation(project(":features:library:api"))
            // A tap on a title opens its details.
            implementation(project(":features:media:api"))
            // The list layout that a Chart is shown in.
            implementation(project(":features:settings:api"))
            implementation(libs.paging.compose)
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
            implementation(project(":features:library:testing"))
            implementation(project(":features:settings:testing"))
        }
    }
}
