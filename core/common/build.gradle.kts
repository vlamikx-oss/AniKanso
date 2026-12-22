// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because `DispatcherProvider` gives out coroutine dispatchers.
            api(libs.kotlinx.coroutines.core)
            // `api`, because `TimeZoneProvider` gives out a `TimeZone`.
            api(appLibs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
