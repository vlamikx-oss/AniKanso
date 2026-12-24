// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.with
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Answers with the sample Viewer, at once and always (ADR-0070). They have no pictures and no page on AniList. One object
 * for the whole app, so that a Sync finds the Viewer options as they were changed.
 */
@SingleIn(AppScope::class)
@Inject
internal class SampleViewerRemoteDataSource(private val sample: SampleData) : ViewerRemoteDataSource {

    private val options = MutableStateFlow(
        with(sample.viewer) { ViewerOptionValues(titleLanguage, staffNameLanguage, scoreFormat, displayAdultContent) },
    )

    override suspend fun update(option: ViewerOption, lane: Lane): Result<Int> {
        options.update { it.with(option) }
        return Result.success(sample.viewer.id)
    }

    override suspend fun viewerOf(candidate: ViewerToken, lane: Lane): Result<ViewerEntity> = viewer(lane)

    override suspend fun viewer(lane: Lane): Result<ViewerEntity> = with(sample.viewer) {
        val options = options.value
        Result.success(
            ViewerEntity(
                id = id,
                name = name,
                avatarMedium = null,
                avatarLarge = null,
                bannerImage = null,
                siteUrl = null,
                titleLanguage = options.titleLanguage,
                staffNameLanguage = options.staffNameLanguage,
                displayAdultContent = options.displayAdultContent,
                scoreFormat = options.scoreFormat,
                animeCustomLists = animeCustomLists,
                mangaCustomLists = emptyList(),
                advancedScoringEnabled = false,
                advancedScoringSections = emptyList(),
            ),
        )
    }
}
