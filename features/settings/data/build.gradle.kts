// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.data")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the generated provider returns `DeviceSettings` and `:app:shared` must see it.
            api(project(":features:settings:api"))
        }
    }
}
