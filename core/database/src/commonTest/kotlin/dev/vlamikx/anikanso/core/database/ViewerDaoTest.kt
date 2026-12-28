// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ViewerDaoTest {

    @Test
    fun theViewerComesBackAsStored() = runViewerTest { database ->
        assertNull(database.viewerDao().viewer().first())
        assertNull(database.viewerDao().id())

        database.viewerWriteDao().replace(testViewer)

        assertEquals(testViewer, database.viewerDao().viewer().first())
        assertEquals(testViewer.id, database.viewerDao().id())
    }

    @Test
    fun thereIsNeverASecondViewer() = runViewerTest { database ->
        val other = testViewer.copy(id = 8, name = "Other")
        database.viewerWriteDao().replace(testViewer)

        database.viewerWriteDao().replace(other)

        assertEquals(other, database.viewerDao().viewer().first())
        assertEquals(1, database.rowsIn("viewer"))
    }

    @Test
    fun theScreensFollowTheViewersOptionsAndAGuestGetsTheGuests() = runViewerTest { database ->
        val options = database.viewerDao().optionValues()
        assertEquals(
            ViewerOptionValues(
                titleLanguage = TitleLanguage.ROMAJI,
                staffNameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
                scoreFormat = ScoreFormat.POINT_100,
                displayAdultContent = false,
            ),
            options.first(),
        )

        database.viewerWriteDao().replace(testViewer)

        assertEquals(
            ViewerOptionValues(
                titleLanguage = TitleLanguage.NATIVE_STYLISED,
                staffNameLanguage = StaffNameLanguage.NATIVE,
                scoreFormat = ScoreFormat.POINT_5,
                displayAdultContent = true,
            ),
            options.first(),
        )
    }

    @Test
    fun anOptionChangesAloneAndOnlyForItsViewer() = runViewerTest { database ->
        val viewers = database.viewerWriteDao()
        val changes = listOf<Pair<suspend (id: Int) -> Unit, ViewerEntity>>(
            Pair({
                viewers.setTitleLanguage(it, TitleLanguage.ENGLISH)
            }, testViewer.copy(titleLanguage = TitleLanguage.ENGLISH)),
            Pair(
                { viewers.setStaffNameLanguage(it, StaffNameLanguage.ROMAJI) },
                testViewer.copy(staffNameLanguage = StaffNameLanguage.ROMAJI),
            ),
            Pair({
                viewers.setScoreFormat(it, ScoreFormat.POINT_3)
            }, testViewer.copy(scoreFormat = ScoreFormat.POINT_3)),
            Pair({ viewers.setDisplayAdultContent(it, false) }, testViewer.copy(displayAdultContent = false)),
        )
        for ((change, changed) in changes) {
            viewers.replace(testViewer)

            change(testViewer.id + 1)
            assertEquals(testViewer, database.viewerDao().viewer().first())

            change(testViewer.id)
            assertEquals(changed, database.viewerDao().viewer().first())
        }
    }

    private fun runViewerTest(test: suspend (AppDatabase) -> Unit) = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        test(database)
        database.close()
    }
}

internal val testViewer = ViewerEntity(
    id = 7,
    name = "Viewer",
    avatarMedium = "m",
    avatarLarge = "l",
    bannerImage = "b",
    siteUrl = "https://anilist.co/user/Viewer",
    titleLanguage = TitleLanguage.NATIVE_STYLISED,
    staffNameLanguage = StaffNameLanguage.NATIVE,
    displayAdultContent = true,
    scoreFormat = ScoreFormat.POINT_5,
    animeCustomLists = listOf("Second", "First, \"quoted\""),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = true,
    advancedScoringSections = listOf("Story", "Characters"),
)
