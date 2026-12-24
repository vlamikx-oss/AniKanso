// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.data")
    id("anikanso.apollo")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the generated providers return its contracts and `:app:shared` must see them.
            api(project(":features:library:api"))
            // The Pending edits are stored as JSON.
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(project(":features:library:testing"))
        }
    }
}
