// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SettingsViewerRepositoryImplTest {

    @Test
    fun theViewerFollowsTheViewersRow() = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val options = ViewerOptionValues(
            titleLanguage = TitleLanguage.NATIVE_STYLISED,
            staffNameLanguage = StaffNameLanguage.NATIVE,
            scoreFormat = ScoreFormat.POINT_5,
            displayAdultContent = true,
        )

        val repository = SettingsViewerRepositoryImpl(database)

        assertNull(repository.viewer().first())

        database.viewerWriteDao().replace(viewer)
        assertEquals(SettingsViewer("Viewer", "m", "l", options), repository.viewer().first())

        database.viewerWriteDao().setScoreFormat(viewer.id, ScoreFormat.POINT_3)
        assertEquals(
            SettingsViewer("Viewer", "m", "l", options.copy(scoreFormat = ScoreFormat.POINT_3)),
            repository.viewer().first(),
        )
        database.close()
    }

    private val viewer = ViewerEntity(
        id = 7,
        name = "Viewer",
        avatarMedium = "m",
        avatarLarge = "l",
        bannerImage = null,
        siteUrl = null,
        titleLanguage = TitleLanguage.NATIVE_STYLISED,
        staffNameLanguage = StaffNameLanguage.NATIVE,
        displayAdultContent = true,
        scoreFormat = ScoreFormat.POINT_5,
        animeCustomLists = emptyList(),
        mangaCustomLists = emptyList(),
        advancedScoringEnabled = false,
        advancedScoringSections = emptyList(),
    )
}
