// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.domain")
    // `data` keeps the Stats in the database as JSON (ADR-0065).
    id("anikanso.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the Stats and the Viewer hold its values, such as `ScoreFormat`.
            api(project(":core:model"))
            // `api`, because the repository gives out flows.
            api(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.core)
        }
    }
}
