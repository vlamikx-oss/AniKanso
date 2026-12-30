// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.presentation")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Whether there is a Viewer, who can edit entries.
            implementation(project(":features:auth:api"))
            // The sheet that edits a title's entry in the Library.
            implementation(project(":features:library:api"))
            // The heart that makes something a Favourite.
            implementation(project(":features:profile:api"))
            // A tap on a title opens its details.
            implementation(project(":features:media:api"))
            // The language of the voice actors.
            implementation(project(":features:settings:api"))
            // The titles come in pages (ADR-0054).
            implementation(libs.paging.compose)
            implementation(project(":core:common"))
            // The words that other Features have too, such as "Share".
            implementation(project(":core:resources"))
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
            implementation(project(":features:profile:testing"))
            implementation(project(":features:settings:testing"))
        }
    }
}
