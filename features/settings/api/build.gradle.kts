// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.api")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because `DeviceSettings` gives out flows of `core:model` types.
            api(project(":core:model"))
            api(libs.kotlinx.coroutines.core)
        }
    }
}
