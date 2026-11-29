// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

import com.apollographql.apollo.gradle.api.ApolloExtension

plugins {
    id("anikanso.kmp.library")
    id("anikanso.metro")
}

// This module holds the GraphQL schema of the whole app. A Feature's `data` Layer adds its operations with
// `anikanso.apollo`, which declares a service of the same name.
apply(plugin = "com.apollographql.apollo")

configure<ApolloExtension> {
    // A build generates the models. An IDE sync doesn't have to wait for them.
    generateSourcesDuringGradleSync.set(false)
    service("service") {
        packageName.set("dev.vlamikx.anikanso.core.network.graphql")
        // Lets other modules generate their operations against this schema.
        generateApolloMetadata.set(true)
        // `./gradlew :core:network:downloadServiceApolloSchemaFromIntrospection` refreshes the schema file.
        introspection {
            endpointUrl.set("https://rickandmortyapi.com/graphql")
            schemaFile.set(file("src/commonMain/graphql/schema.graphqls"))
        }
    }
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the graph bindings take `BuildInfo` and give out the two clients.
            api(project(":core:common"))
            api(libs.apollo.runtime)
            api(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kermit)
        }
        commonTest.dependencies {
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
    }
}
