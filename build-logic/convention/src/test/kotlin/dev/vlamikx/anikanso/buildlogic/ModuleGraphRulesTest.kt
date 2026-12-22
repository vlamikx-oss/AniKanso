// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Layer rules (`[AF-ARCH-01]`…`[AF-ARCH-09]`) over the module graph that module-graph-assert reads. */
class ModuleGraphRulesTest {
    @Test
    fun `the graph of the template breaks no rule`() {
        val edges = listOf(
            ":app:android" to ":app:shared",
            ":app:android" to ":core:designsystem",
            ":app:desktop" to ":app:shared",
            ":app:desktop" to ":core:common",
            ":app:shared" to ":features:characters:data",
            ":app:shared" to ":features:characters:presentation",
            ":app:shared" to ":core:network",
            ":core:testing" to ":core:ui",
            ":core:ui" to ":core:designsystem",
            ":core:ui" to ":core:resources",
            ":core:ui" to ":core:common",
            ":core:network" to ":core:common",
            ":core:database" to ":core:common",
            ":core:ui" to ":core:model",
            ":core:network" to ":core:model",
            ":core:database" to ":core:model",
            ":core:sample" to ":core:model",
            ":features:characters:api" to ":core:navigation",
            ":features:characters:domain" to ":core:common",
            ":features:characters:data" to ":features:characters:domain",
            ":features:characters:data" to ":features:characters:api",
            ":features:characters:data" to ":core:database",
            ":features:characters:data" to ":core:sample",
            ":features:characters:presentation" to ":features:characters:domain",
            ":features:characters:presentation" to ":features:settings:api",
            ":features:characters:presentation" to ":core:ui",
            ":features:characters:api" to ":core:model",
            ":features:characters:domain" to ":core:model",
            ":features:characters:data" to ":core:model",
            ":features:characters:presentation" to ":core:model",
            ":features:characters:testing" to ":features:characters:api",
            ":features:characters:testing" to ":core:model",
            ":features:characters:testing" to ":core:common",
        )

        assertEquals(emptyList(), moduleGraphViolations(edges))
    }

    @Test
    fun `a domain that depends on its own api breaks AF-ARCH-01 and nothing else`() {
        val violations = moduleGraphViolations(listOf(":features:characters:domain" to ":features:characters:api"))

        assertEquals(1, violations.size)
        assertEquals(
            "[AF-ARCH-01] :features:characters:domain depends on :features:characters:api, at " +
                "features/characters/domain/build.gradle.kts (or a convention plugin it applies). Fix: remove the " +
                "dependency; move the types both need to a core module such as core:model. " +
                "Why: docs/adr/0043-domain-independent-of-api.md",
            violations.single(),
        )
    }

    @Test
    fun `each Layer rule names its own ID`() {
        val cases = mapOf(
            ":features:characters:domain" to ":core:network" to "AF-ARCH-02",
            ":features:characters:api" to ":core:ui" to "AF-ARCH-03",
            ":features:characters:data" to ":features:settings:data" to "AF-ARCH-04",
            ":features:characters:data" to ":features:characters:presentation" to "AF-ARCH-04",
            ":features:characters:presentation" to ":features:characters:data" to "AF-ARCH-05",
            ":features:characters:domain" to ":core:sample" to "AF-ARCH-02",
            ":features:characters:presentation" to ":features:settings:domain" to "AF-ARCH-05",
            ":features:characters:presentation" to ":core:sample" to "AF-ARCH-05",
            ":core:navigation" to ":features:characters:api" to "AF-ARCH-06",
            ":core:common" to ":core:ui" to "AF-ARCH-07",
            ":core:designsystem" to ":core:network" to "AF-ARCH-07",
            ":core:designsystem" to ":core:model" to "AF-ARCH-07",
            ":core:datastore" to ":core:model" to "AF-ARCH-07",
            ":core:model" to ":core:common" to "AF-ARCH-07",
            ":core:sample" to ":core:common" to "AF-ARCH-07",
            ":app:android" to ":features:characters:presentation" to "AF-ARCH-08",
            ":features:characters:data" to ":core:testing" to "AF-ARCH-09",
            ":features:characters:data" to ":features:characters:testing" to "AF-ARCH-09",
            ":features:characters:presentation" to ":features:settings:testing" to "AF-ARCH-09",
            ":app:shared" to ":features:settings:testing" to "AF-ARCH-09",
            ":features:characters:testing" to ":features:characters:domain" to "AF-ARCH-09",
            ":features:characters:testing" to ":features:settings:api" to "AF-ARCH-09",
            ":features:characters:testing" to ":core:testing" to "AF-ARCH-09",
        )
        for ((edge, id) in cases) {
            val violations = moduleGraphViolations(listOf(edge))
            assertEquals(listOf(id), violations.map { it.substringAfter('[').substringBefore(']') }, "$edge")
        }
    }

    @Test
    fun `module-graph-assert gets a well-formed expression for each of the nine graph rules`() {
        assertEquals(17, moduleGraphExpressions().size)
        assertTrue(moduleGraphExpressions().all { it.split(" -X> ").size == 2 })
    }
}
