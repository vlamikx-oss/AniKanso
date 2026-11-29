// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import androidx.baselineprofile.gradle.consumer.BaselineProfileConsumerExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Packs the baseline profile that `:baselineprofile` generates into the app (ADR-0034). The profile is committed under
 * `src/release/generated/baselineProfiles/`, so a release build reads it and never needs a device. Dex layout
 * optimization stays off: it rewrites the dex order from the startup profile, which a rebuild can't reproduce.
 */
internal fun Project.configureBaselineProfileConsumer() {
    pluginManager.apply("androidx.baselineprofile")
    extensions.configure<BaselineProfileConsumerExtension> {
        dexLayoutOptimization = false
        // `generateBaselineProfile` writes into the source folder, where it is reviewed and committed.
        saveInSrc = true
        automaticGenerationDuringBuild = false
    }
    if (reproducibleBuild) skipArtProfileTasks()
}
