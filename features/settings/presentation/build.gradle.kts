// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.presentation")
    // "Report a problem" fills in the form, and a test compares the two.
    id("anikanso.bugreport.form")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Who is using the app, and the login.
            implementation(project(":features:auth:api"))
            // The "Retry" button.
            implementation(project(":core:resources"))
            // The licences list.
            implementation(appLibs.aboutlibraries.compose.m3)
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
            implementation(project(":features:settings:testing"))
        }
    }
}
