// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

/**
 * Facts about this build of the app that common code can't find out by itself. The Composition root gives them to
 * the dependency graph on each platform.
 */
data class BuildInfo(
    /**
     * Whether this is a debug build. A debug build logs what it does. Any other build logs warnings and errors only
     * (ADR-0018).
     */
    val debug: Boolean,
    /**
     * Whether the app runs on the bundled sample data instead of the live API. The Gradle property
     * `anikanso.sample.offline=true` turns it on, on both platforms (ADR-0070).
     */
    val offlineSample: Boolean,
    /**
     * The AniList client this build logs in with, which AniList redirects to this build alone (ADR-0069). It is public. The
     * Gradle properties `anikanso.anilist.*ClientId` hold one for each.
     */
    val aniListClientId: String,
    /** The version as people read it, such as `1.2.0`. The root `version.properties` has both numbers (ADR-0022). */
    val versionName: String,
    /** The same version as the number Android compares. */
    val versionCode: Int,
)
