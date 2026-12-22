// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.apollographql.apollo.gradle.api.ApolloExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * GraphQL operations for a Feature's `data` Layer. They are the `.graphql` files in `src/commonMain/graphql`.
 *
 * The schema lives in `:core:network`, which declares the same service with `anikanso.apollo.schema`. The models
 * generated here are `internal`, so a GraphQL type never leaves the `data` Layer (ADR-0031).
 */
class ApolloConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.apollographql.apollo")

        extensions.configure<ApolloExtension> {
            // A build generates the models. An IDE sync doesn't have to wait for them.
            generateSourcesDuringGradleSync.set(false)
            service(APOLLO_SERVICE) {
                packageName.set("$modulePackage.graphql")
                dependsOn(project(SCHEMA_MODULE))
                generateAsInternal.set(true)
            }
        }
        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.commonTest.dependencies {
                // Fakes the network at Apollo's transport, for tests of an Apollo remote data source.
                implementation(libs.library("apollo-testing-support"))
            }
        }
    }
}

/**
 * The GraphQL schema of the whole app, which `:core:network` holds. Every Feature's operations compile against it:
 * the module publishes Apollo's metadata, and `anikanso.apollo` depends on it.
 *
 * The schema is `src/commonMain/graphql/schema.graphqls`. The module's build script names only the API it describes,
 * in `graphqlSchema { introspectionUrl = … }`: `downloadServiceApolloSchemaFromIntrospection` refreshes the file from
 * there. `checkLiveSchema` checks every module's operations against what that API serves now.
 */
class ApolloSchemaConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.apollographql.apollo")
        val schema = extensions.create<GraphqlSchemaExtension>("graphqlSchema")

        extensions.configure<ApolloExtension> {
            generateSourcesDuringGradleSync.set(false)
            service(APOLLO_SERVICE) {
                packageName.set("$modulePackage.graphql")
                // Lets other modules generate their operations against this schema.
                generateApolloMetadata.set(true)
                introspection {
                    endpointUrl.set(schema.introspectionUrl)
                    schemaFile.set(file("src/commonMain/graphql/schema.graphqls"))
                }
            }
        }
        registerCheckLiveSchema(schema.introspectionUrl)
    }
}

/** What `anikanso.apollo.schema` asks of its module. */
interface GraphqlSchemaExtension {
    /** The GraphQL endpoint that the schema file is downloaded from. */
    val introspectionUrl: Property<String>
}

/** The service name. `:core:network` declares the schema under the same name. */
private const val APOLLO_SERVICE = "service"

/** The module that holds the GraphQL schema. */
internal const val SCHEMA_MODULE = ":core:network"
