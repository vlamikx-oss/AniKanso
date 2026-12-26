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
            // "Browse Discover" opens it.
            implementation(project(":features:discover:api"))
            // The +1, the changes that wait to sync, and the sheet that edits an entry.
            implementation(project(":features:library:api"))
            // A title opens its details.
            implementation(project(":features:media:api"))
            // The list layout.
            implementation(project(":features:settings:api"))
            // The "Retry" button.
            implementation(project(":core:resources"))
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
            implementation(project(":features:library:testing"))
            implementation(project(":features:settings:testing"))
        }
    }
}
