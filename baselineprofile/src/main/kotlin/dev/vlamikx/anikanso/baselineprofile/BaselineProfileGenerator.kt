// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Writes the app's baseline and startup profiles: `./gradlew :app:android:generateBaselineProfile` with an emulator
 * or device on Android 13 or later connected. The plugin copies them to
 * `app/android/src/release/generated/baselineProfiles/`, where they are reviewed and committed (ADR-0034).
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = APP_PACKAGE, includeInStartupProfile = true) {
        startApp()
    }
}
