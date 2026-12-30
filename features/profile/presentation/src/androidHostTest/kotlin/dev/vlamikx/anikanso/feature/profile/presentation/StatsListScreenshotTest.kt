// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.testing.screenshot.ScreenshotTest
import dev.vlamikx.anikanso.core.testing.screenshot.captureFormFactors
import kotlin.test.Test

/** The list tabs of the Stats, in every window of the form-factor matrix. */
class StatsListScreenshotTest : ScreenshotTest() {

    @Test
    fun animeGenres() = captureFormFactors("StatsScreen_AnimeGenres") { StatsAnimeGenresPreview() }

    @Test
    fun animeTags() = captureFormFactors("StatsScreen_AnimeTags") { StatsAnimeTagsPreview() }

    @Test
    fun animeStaff() = captureFormFactors("StatsScreen_AnimeStaff") { StatsAnimeStaffPreview() }

    @Test
    fun animeVoiceActors() = captureFormFactors("StatsScreen_AnimeVoiceActors") { StatsAnimeVoiceActorsPreview() }

    @Test
    fun animeStudios() = captureFormFactors("StatsScreen_AnimeStudios") { StatsAnimeStudiosPreview() }

    @Test
    fun mangaGenres() = captureFormFactors("StatsScreen_MangaGenres") { StatsMangaGenresPreview() }

    @Test
    fun mangaTags() = captureFormFactors("StatsScreen_MangaTags") { StatsMangaTagsPreview() }

    @Test
    fun mangaStaff() = captureFormFactors("StatsScreen_MangaStaff") { StatsMangaStaffPreview() }

    @Test
    fun emptyList() = captureFormFactors("StatsScreen_EmptyList") { StatsEmptyListPreview() }

    @Test
    fun unscoredList() = captureFormFactors("StatsScreen_UnscoredList") { StatsUnscoredListPreview() }

    @Test
    fun loadingList() = captureFormFactors("StatsScreen_LoadingList") { StatsLoadingListPreview() }
}
