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
            // A tap on a character, someone of the staff or a studio opens its page.
            implementation(project(":features:credits:api"))
            // A tap on a genre or a tag of the Stats opens the search for it.
            implementation(project(":features:discover:api"))
            // A tap on a favourite title opens its details.
            implementation(project(":features:media:api"))
            // The gear opens the Settings.
            implementation(project(":features:settings:api"))
            // The words for scores and the "Retry" button.
            implementation(project(":core:resources"))
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
        }
    }
}
