// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.kmp.compose")
    // The background jobs and the deep links are Android code, and so is what a bug report says of an Android device.
    id("anikanso.android.hosttest")
    id("anikanso.metro")
    // The licences list, which names every library the app ships.
    id("anikanso.licences")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:database"))
            implementation(project(":core:datastore"))
            implementation(project(":core:designsystem"))
            implementation(project(":core:navigation"))
            implementation(project(":core:network"))
            // The names of the shortcuts that the screens add, such as "Back".
            implementation(project(":core:resources"))
            // The Offline sample, which the graph gives to the sample remote data sources.
            implementation(project(":core:sample"))
            // The app-wide keyboard shortcuts.
            implementation(project(":core:ui"))
            implementation(project(":features:auth:api"))
            implementation(project(":features:auth:data"))
            implementation(project(":features:auth:presentation"))
            implementation(project(":features:library:api"))
            implementation(project(":features:library:data"))
            implementation(project(":features:library:presentation"))
            implementation(project(":features:settings:api"))
            implementation(project(":features:settings:data"))
            implementation(project(":features:settings:presentation"))
            implementation(project(":features:discover:api"))
            implementation(project(":features:discover:data"))
            implementation(project(":features:discover:presentation"))
            implementation(project(":features:profile:api"))
            implementation(project(":features:profile:data"))
            implementation(project(":features:profile:presentation"))
            implementation(project(":features:home:api"))
            implementation(project(":features:home:data"))
            implementation(project(":features:home:presentation"))
            implementation(project(":features:media:api"))
            implementation(project(":features:media:data"))
            implementation(project(":features:media:presentation"))
            implementation(project(":features:credits:api"))
            implementation(project(":features:credits:data"))
            implementation(project(":features:credits:presentation"))
            implementation(project(":features:notifications:api"))
            implementation(project(":features:notifications:data"))
            implementation(project(":features:notifications:presentation"))
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
            implementation(libs.kermit)
            // The lifecycle of the whole app, which a Sync on returning to it follows.
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.lifecycle.viewmodel.navigation3)
            implementation(libs.metrox.viewmodel.compose)
            implementation(libs.navigation3.ui)
        }
        commonTest.dependencies {
            // Reads the generated licences list back, as the screen does.
            implementation(appLibs.aboutlibraries.compose.m3)
            // `InMemorySettingsFile`, for the window placement kept across launches, and the test clock.
            implementation(project(":core:testing"))
            implementation(project(":features:auth:testing"))
            implementation(project(":features:library:testing"))
            implementation(project(":features:notifications:testing"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            // Tells when the app comes to the foreground, whichever Activity does.
            implementation(libs.lifecycle.process)
            // `api`, because the `Application` gives WorkManager its `Configuration`.
            api(appLibs.androidx.work.runtime)
        }
        named("androidHostTest") {
            dependencies {
                implementation(project(":core:testing"))
                implementation(project(":features:auth:testing"))
                implementation(project(":features:library:testing"))
                implementation(project(":features:settings:testing"))
                implementation(appLibs.androidx.work.testing)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.robolectric)
            }
        }
        jvmMain.dependencies {
            // `api`, because the desktop entry point passes `AppDirs` and `BuildInfo` in.
            api(project(":core:common"))
            // The session bus, for the one instance and the notifications (ADR-0071).
            implementation(appLibs.dbus.java.core)
            runtimeOnly(appLibs.dbus.java.transport)
            // Gives the desktop app its main dispatcher.
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}
