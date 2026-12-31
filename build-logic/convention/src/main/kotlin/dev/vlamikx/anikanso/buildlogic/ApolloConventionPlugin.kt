// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.apollographql.apollo.gradle.api.ApolloExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.the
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
        }
        operations(GraphQlApi.ANILIST)
        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.commonTest.dependencies {
                // Fakes the network at Apollo's transport, for tests of an Apollo remote data source.
                implementation(libs.library("apollo-testing-support"))
            }
        }
    }
}

/**
 * Adds operations for AnimeThemes.moe to a `data` Layer that has `anikanso.apollo`'s for AniList (ADR-0079). They are
 * the `.graphql` files in `src/commonMain/graphql-animethemes`, apart from AniList's, whose schema is another one.
 */
class ApolloAnimeThemesConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(ApolloConventionPlugin::class.java)
        operations(GraphQlApi.ANIME_THEMES)
    }
}

/** Generates `internal` models from this module's operations for [api]. */
private fun Project.operations(api: GraphQlApi) = the<ApolloExtension>().service(api.serviceName) {
    srcDir("src/commonMain/${api.folder}")
    packageName.set(modulePackage + api.packageSuffix)
    dependsOn(project(SCHEMA_MODULE))
    generateAsInternal.set(true)
}

/**
 * The GraphQL schemas of the whole app, which `:core:network` holds. Every Feature's operations compile against them:
 * the module publishes Apollo's metadata, and `anikanso.apollo` depends on it.
 *
 * AniList's is `src/commonMain/graphql/schema.graphqls`. The module's build script names only the API it describes,
 * in `graphqlSchema { introspectionUrl = … }`: `downloadServiceApolloSchemaFromIntrospection` refreshes the file from
 * there. `checkLiveSchema` checks every module's operations against what that API serves now. A second API has the
 * same in a folder of its own, with [GraphqlSchemaExtension.animeThemes].
 */
class ApolloSchemaConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.apollographql.apollo")
        val schema = extensions.create<GraphqlSchemaExtension>("graphqlSchema", target)

        extensions.configure<ApolloExtension> { generateSourcesDuringGradleSync.set(false) }
        tasks.register(CI_WATCH) {
            group = "verification"
            description = "Runs the checks against live APIs, as CI does every week."
        }
        schema(GraphQlApi.ANILIST, schema.introspectionUrl)
    }
}

/** Declares the schema of [api], which [introspectionUrl] serves, and checks it with `ciWatch`. */
private fun Project.schema(api: GraphQlApi, introspectionUrl: Provider<String>) {
    val folder = "src/commonMain/${api.folder}"
    the<ApolloExtension>().service(api.serviceName) {
        srcDir(folder)
        packageName.set(modulePackage + api.packageSuffix)
        // Lets other modules generate their operations against this schema.
        generateApolloMetadata.set(true)
        introspection {
            endpointUrl.set(introspectionUrl)
            schemaFile.set(file("$folder/schema.graphqls"))
        }
    }
    val check = registerCheckLiveSchema(api, introspectionUrl)
    tasks.named(CI_WATCH) { dependsOn(check) }
}

/** What `anikanso.apollo.schema` asks of its module. */
abstract class GraphqlSchemaExtension(private val project: Project) {
    /** The GraphQL endpoint that AniList's schema file is downloaded from. */
    abstract val introspectionUrl: Property<String>

    /** Adds AnimeThemes.moe's schema, in `src/commonMain/graphql-animethemes`, downloaded from [introspectionUrl]. */
    fun animeThemes(introspectionUrl: String) =
        project.schema(GraphQlApi.ANIME_THEMES, project.provider { introspectionUrl })
}

/** The GraphQL APIs the app asks. */
internal enum class GraphQlApi(
    /** The API's name, for the messages. */
    val label: String,
    /** The name of the Apollo service. `:core:network` declares the schema under the same name. */
    val serviceName: String,
    /** The folder in `src/commonMain` that has the schema and the operations. */
    val folder: String,
    /** What the package of the generated models has after the module's. */
    val packageSuffix: String,
    /** What the names of the live check's tasks and files end with. */
    val taskSuffix: String,
) {
    ANILIST("AniList", "service", "graphql", ".graphql", ""),
    ANIME_THEMES("AnimeThemes.moe", "animethemes", "graphql-animethemes", ".graphql.animethemes", "AnimeThemes"),
}

/** The module that holds the GraphQL schema. */
internal const val SCHEMA_MODULE = ":core:network"
