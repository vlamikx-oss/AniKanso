// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    // Compose, for the screenshot harness, which takes the composable to capture.
    id("anikanso.kmp.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because a test that uses these helpers also uses the types and libraries behind them.
            api(project(":core:common"))
            api(project(":core:datastore"))
            api(project(":core:ui"))
            // `api`, because a test of the network code gives `ScriptedHttpEngine` to an Apollo client.
            api(libs.apollo.runtime)
            api(libs.kotlinx.coroutines.test)
            // The settings file of `InMemorySettingsFile`.
            implementation(libs.okio.fakefilesystem)
            api(libs.paging.common)
            api(libs.paging.testing)
            api(libs.turbine)
        }
        androidMain.dependencies {
            // The form factors to capture, and the theme the captures are drawn in.
            implementation(project(":core:designsystem"))
            // The pictures `WithTestCover` gives to Coil.
            implementation(libs.coil.compose)
            // `api`, because a screenshot test runs with Robolectric's runner and may use Roborazzi directly.
            api(libs.robolectric)
            api(libs.roborazzi)
            api(libs.roborazzi.compose)
            api(libs.roborazzi.accessibility.check)
            // The accessibility checks reach the screen through Espresso, which has to know the Android it runs on.
            implementation(libs.androidx.test.espresso.core)
        }
    }
}
