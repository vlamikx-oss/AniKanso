// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReproducibleBuildTest {
    @Test
    fun `disables every task that compiles, merges or expands the ART profile`() {
        for (name in listOf(
            "compileReleaseArtProfile",
            "mergeReleaseArtProfile",
            "expandReleaseArtProfileWildcards",
            "compileBenchmarkReleaseArtProfile",
        )) {
            assertTrue(disabledByReproducibleBuild(name), name)
        }
    }

    @Test
    fun `keeps the tasks that build the rest of the APK`() {
        for (name in listOf(
            "assembleRelease",
            "minifyReleaseWithR8",
            "packageRelease",
            "mergeReleaseResources",
            "lintDebug",
            // Deletes the profile an earlier build left behind, so it has to run.
            "cleanCompileReleaseArtProfile",
        )) {
            assertFalse(disabledByReproducibleBuild(name), name)
        }
    }
}
