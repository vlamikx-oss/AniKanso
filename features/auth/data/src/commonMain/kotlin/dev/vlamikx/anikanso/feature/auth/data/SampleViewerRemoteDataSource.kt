// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.Inject

/** Answers with the sample Viewer, at once and always (ADR-0070). They have no pictures and no page on AniList. */
@Inject
internal class SampleViewerRemoteDataSource(private val sample: SampleData) : ViewerRemoteDataSource {

    override suspend fun viewerOf(candidate: ViewerToken, lane: Lane): Result<ViewerEntity> = viewer(lane)

    override suspend fun viewer(lane: Lane): Result<ViewerEntity> = with(sample.viewer) {
        Result.success(
            ViewerEntity(
                id = id,
                name = name,
                avatarMedium = null,
                avatarLarge = null,
                bannerImage = null,
                siteUrl = null,
                titleLanguage = titleLanguage,
                staffNameLanguage = staffNameLanguage,
                displayAdultContent = displayAdultContent,
                scoreFormat = scoreFormat,
                animeCustomLists = animeCustomLists,
                mangaCustomLists = emptyList(),
                advancedScoringEnabled = false,
                advancedScoringSections = emptyList(),
            ),
        )
    }
}
