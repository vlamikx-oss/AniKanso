// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.data")
    id("anikanso.apollo")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the generated provider returns `Session` and `:app:shared` must see it.
            api(project(":features:auth:api"))
            // Reads the claims in the token.
            implementation(libs.kotlinx.serialization.json)
        }
    }
}
