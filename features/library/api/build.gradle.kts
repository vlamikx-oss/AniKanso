// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// The Library's NavKeys, and what other Features change and read in it.
plugins {
    id("anikanso.feature.api")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because an event of the Outbox names the media it is about.
            api(project(":core:model"))
            // `api`, because `LibraryOutbox` gives out a flow.
            api(libs.kotlinx.coroutines.core)
        }
    }
}
