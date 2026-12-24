// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.domain")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the account holds the Viewer options.
            api(project(":core:model"))
        }
    }
}
