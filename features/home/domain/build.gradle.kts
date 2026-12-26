// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.domain")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because what Home lists is made of `MediaCard`s.
            api(project(":core:model"))
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            // The fixed time.
            implementation(project(":core:testing"))
        }
    }
}
