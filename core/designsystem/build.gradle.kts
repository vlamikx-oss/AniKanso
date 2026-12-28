// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// Tokens, the theme, adaptive primitives and stateless components. The only module that may opt in to the
// experimental Styles, mediaQuery, Grid and FlexBox APIs (ADR-0014).
plugins {
    id("anikanso.kmp.compose")
    // The Android side reads `mediaQuery` and dynamic colour, and its mapping is tested on the Android host. The
    // components and the adaptive chrome have screenshot tests there too.
    id("anikanso.screenshots")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the app chrome passes the scaffold's types through.
            api(libs.compose.material3.adaptive.navigation.suite)
            // The words several modules share, such as "Retry".
            implementation(project(":core:resources"))
            // The window size class, which picks the navigation bar or rail.
            implementation(libs.compose.material3.adaptive)
            // `CoverImage` draws every picture; the Composition root sets the image loader up (ADR-0026).
            implementation(libs.coil.compose)
            implementation(libs.kotlinx.collections.immutable)
            // `api`, because `DayPicker` takes and gives a day.
            api(appLibs.kotlinx.datetime)
            implementation(libs.materialkolor.core)
            // `ReorderableAdaptiveGrid` wraps it, so no Feature imports it (ADR-0068).
            implementation(appLibs.reorderable)
        }
        androidMain.dependencies {
            // `enableEdgeToEdge()`, which styles the system bars for the app's theme rather than the system's.
            implementation(libs.androidx.activity.compose)
        }
    }
}
