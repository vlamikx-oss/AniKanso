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
            // `api`, because the repository gives out a whole list as Paging's `PagingData` (ADR-0054).
            api(libs.paging.common)
        }
    }
}
