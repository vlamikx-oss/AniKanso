// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.apollographql.apollo.gradle.api.ApolloExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * GraphQL operations for a Feature's `data` Layer. They are the `.graphql` files in `src/commonMain/graphql`.
 *
 * The schema lives in `:core:network`, which declares the same service with the Apollo plugin itself. The models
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
                // Fakes the network at Apollo's transport, for tests of a repository.
                implementation(libs.library("apollo-testing-support"))
            }
        }
    }
}

/** The service name. `:core:network` declares the schema under the same name. */
private const val APOLLO_SERVICE = "service"

/** The module that holds the GraphQL schema. */
private const val SCHEMA_MODULE = ":core:network"
