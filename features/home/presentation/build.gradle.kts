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
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
        }
    }
}
