// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes the app's baseline and startup profiles from the five journeys a person makes most (ADR-0077):
 * `./gradlew :app:android:generateBaselineProfile -Panikanso.sample.offline=true` with an emulator or device on Android
 * 13 or later connected. The plugin merges the journeys into `app/android/src/release/generated/baselineProfiles/`,
 * where they are reviewed and committed (ADR-0034).
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** The only journey in the startup profile, which is for what every start needs. */
    @Test
    fun coldStart() = record(isStartup = true) {}

    @Test
    fun library() = record { browseLibrary() }

    @Test
    fun mediaDetails() = record { readMediaDetails() }

    @Test
    fun editEntrySheet() = record { editEntry() }

    @Test
    fun discoverAndSearch() = record { discover() }

    /** Each run starts the app anew, so that an edit or an open screen of the run before is gone. */
    private fun record(isStartup: Boolean = false, journey: MacrobenchmarkScope.() -> Unit) =
        rule.collect(packageName = APP_PACKAGE, includeInStartupProfile = isStartup) {
            startToHome()
            journey()
        }
}
