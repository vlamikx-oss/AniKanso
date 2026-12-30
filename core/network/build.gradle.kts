// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.kmp.library")
    // Android's own word on the network is Android code.
    id("anikanso.android.hosttest")
    id("anikanso.metro")
    // This module holds the GraphQL schema of the whole app. A Feature's `data` Layer adds its operations with
    // `anikanso.apollo`.
    id("anikanso.apollo.schema")
}

graphqlSchema {
    // The API that `src/commonMain/graphql/schema.graphqls` describes.
    // `./gradlew :core:network:downloadServiceApolloSchemaFromIntrospection` refreshes the file from it.
    introspectionUrl = "https://graphql.anilist.co"
    // The same for `src/commonMain/graphql-animethemes`, whose task is
    // `downloadAnimethemesApolloSchemaFromIntrospection`.
    animeThemes(introspectionUrl = "https://graphql.animethemes.moe")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the graph bindings take `BuildInfo` and give out the clients.
            api(project(":core:common"))
            // `api`, because the card mappers give out `MediaCard` and `PersonCard`.
            api(project(":core:model"))
            api(libs.apollo.runtime)
            api(libs.ktor.client.core)
            implementation(libs.ktor.client.logging)
            implementation(libs.kermit)
        }
        commonTest.dependencies {
            // The test clock and the scripted server.
            implementation(project(":core:testing"))
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
        // Each target names its Ktor engine, and no code does (ADR-0031). Both use OkHttp.
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        named("androidHostTest") {
            dependencies {
                implementation(libs.robolectric)
            }
        }
    }
}
