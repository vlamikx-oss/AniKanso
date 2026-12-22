// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.domain")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the start rule gives out a `SessionState`.
            api(project(":core:model"))
        }
    }
}
