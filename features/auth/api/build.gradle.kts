// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.api")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because `Session` gives out a flow of `SessionState`.
            api(project(":core:model"))
            api(libs.kotlinx.coroutines.core)
        }
    }
}
