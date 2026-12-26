// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.domain")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the page holds a `MediaCard`.
            api(project(":core:model"))
            // `api`, because the repository gives out flows.
            api(libs.kotlinx.coroutines.core)
        }
    }
}
