// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.presentation")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Who is using the app, and the login.
            implementation(project(":features:auth:api"))
            // The page of a character.
            implementation(project(":features:credits:api"))
            // A genre, a tag and a Season open there.
            implementation(project(":features:discover:api"))
            // The sheet that edits a title's entry in the Library.
            implementation(project(":features:library:api"))
            // The heart that makes something a Favourite.
            implementation(project(":features:profile:api"))
            // A Viewer turns adult content on in the Settings, and picks the language of the voice actors.
            implementation(project(":features:settings:api"))
            // The whole lists come in pages (ADR-0054).
            implementation(libs.paging.compose)
            // The device's time zone.
            implementation(project(":core:common"))
            // The words for lengths, scores and countdowns.
            implementation(project(":core:resources"))
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
            implementation(project(":features:library:testing"))
            implementation(project(":features:profile:testing"))
            implementation(project(":features:settings:testing"))
        }
    }
}
