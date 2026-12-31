// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// Profile's NavKeys, and the heart that other Features show.
plugins {
    id("anikanso.feature.api")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because a key holds a `MediaType`.
            api(project(":core:model"))
            // `api`, because `Favourites` gives out a flow.
            api(libs.kotlinx.coroutines.core)
        }
    }
}
