// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.api")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because a key holds a `MediaType`.
            api(project(":core:model"))
        }
    }
}
