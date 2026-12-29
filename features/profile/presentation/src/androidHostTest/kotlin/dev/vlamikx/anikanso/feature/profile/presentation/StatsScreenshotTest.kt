// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The Stats in each of their states, in every window of the form-factor matrix. */
class StatsScreenshotTest : ScreenshotTest() {

    @Test
    fun anime() = captureFormFactors("StatsScreen_Anime") { StatsAnimePreview() }

    @Test
    fun manga() = captureFormFactors("StatsScreen_Manga") { StatsMangaPreview() }

    @Test
    fun smileys() = captureFormFactors("StatsScreen_Smileys") { StatsSmileysPreview() }

    @Test
    fun loading() = captureFormFactors("StatsScreen_Loading") { StatsLoadingPreview() }

    @Test
    fun empty() = captureFormFactors("StatsScreen_Empty") { StatsEmptyPreview() }

    @Test
    fun failed() = captureFormFactors("StatsScreen_Failed") { StatsFailedPreview() }

    @Test
    fun lapsed() = captureFormFactors("StatsScreen_Lapsed") { StatsLapsedPreview() }

    @Test
    fun guest() = captureFormFactors("StatsScreen_Guest") { StatsGuestPreview() }
}
