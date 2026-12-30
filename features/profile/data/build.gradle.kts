// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.data")
    // The Feature's GraphQL operations, in src/commonMain/graphql.
    id("anikanso.apollo")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The heart that other Features show, which this Layer implements.
            api(project(":features:profile:api"))
            // The Stats in the database.
            implementation(libs.kotlinx.serialization.json)
        }
    }
}
