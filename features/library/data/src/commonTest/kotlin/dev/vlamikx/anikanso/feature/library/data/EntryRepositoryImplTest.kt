// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.library.data.ScriptedLibraryRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.library.domain.CustomListChoice
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.EntryListing
import dev.vlamikx.anikanso.feature.library.domain.EntryScore
import dev.vlamikx.anikanso.feature.library.domain.ListingChange
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.SectionScore
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** One title for the edit sheet, on a real database. */
class EntryRepositoryImplTest {

    @Test
    fun aTitleTheDeviceDoesNotKnowIsLoadedOnceAskedFor() = runStepTest {
        val card = libraryEntry(mediaId = 1).media
        remote.enqueueMedia(Result.failure(AppError.Network()))
        remote.enqueueMedia(Result.success(card))

        assertNull(entries.title(1).first())
        assertIs<AppError.Network>(entries.load(1).exceptionOrNull())
        assertNull(entries.title(1).first())

        assertEquals(Result.success(Unit), entries.load(1))
        val title = assertNotNull(entries.title(1).first())
        assertEquals(card to null, title.media to title.entry)
        assertEquals(TitleLanguage.ROMAJI, title.titleLanguage)
        assertEquals(listOf(Lane.Now, Lane.Now), remote.calls.filterIsInstance<Call.Media>().map { it.lane })
    }

    @Test
    fun anAdultTitleIsHiddenWhileThoseAreOff() = runStepTest {
        val adult = libraryEntry(mediaId = 1).media.copy(isAdult = true)
        database.catalogueDao().upsert(media = listOf(adult))

        assertEquals(true, entries.title(1).first()?.hidden)
        database.viewerWriteDao().replace(viewer(id = 7).copy(displayAdultContent = true))
        assertEquals(false, entries.title(1).first()?.hidden)
        database.sessionDataDao().wipe()
        database.catalogueDao().upsert(media = listOf(adult))
        assertEquals(true, entries.title(1).first()?.hidden)
    }

    @Test
    fun aPickIsStoredAndTheNextTakesItsPlace() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))

        entries.title(1).test {
            assertEquals(MediaListStatus.CURRENT, awaitItem()?.entry?.status)

            val completed = entries.pickStatus(1, MediaListStatus.COMPLETED, last = null)
            assertEquals(completed?.after, awaitItem()?.entry)
            assertEquals(12, completed?.after?.progress)

            entries.pickStatus(1, MediaListStatus.CURRENT, last = completed)
            assertEquals(completed?.before, awaitItem()?.entry)
        }
        assertEquals(emptyMap(), pendingEdit(1))
    }

    @Test
    fun pickingForATitleThatWasRemovedChangesNothing() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))
        actions.remove(1)

        assertNull(entries.pickStatus(1, MediaListStatus.PAUSED, last = null))
        assertNull(entries.title(1).first()?.entry)
    }

    @Test
    fun eachChangeIsPendingInItsOwnField() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1, type = MediaType.MANGA))

        entries.change(1, EntryChange.Progress(5))
        entries.change(1, EntryChange.Volumes(2))
        entries.change(1, EntryChange.Rewatches(4))
        entries.change(1, EntryChange.Started(null))
        entries.change(1, EntryChange.Completed(PartialDate(2025, 12, 31)))
        entries.writeNotes(1, " Mine\n")

        assertEquals(
            mapOf(
                PendingField.PROGRESS to ("3" to "5"),
                PendingField.PROGRESS_VOLUMES to ("0" to "2"),
                PendingField.REWATCHES to ("0" to "4"),
                PendingField.STARTED_ON to ("""{"year":2026,"month":1,"day":null}""" to "null"),
                PendingField.COMPLETED_ON to ("null" to """{"year":2025,"month":12,"day":31}"""),
                PendingField.NOTES to ("null" to """"Mine""""),
            ),
            pendingEdit(1),
        )
        assertEquals("Mine", entries.title(1).first()?.notes)

        // Back at what AniList has, there is nothing to send.
        entries.writeNotes(1, " ")
        assertEquals(null, pendingEdit(1)[PendingField.NOTES])
        assertEquals("", entries.title(1).first()?.notes)
    }

    @Test
    fun theCustomListsArePendingAsOneSetAndHideAndPrivateEachByItself() = runStepTest {
        database.viewerWriteDao().replace(viewer(id = 7).copy(animeCustomLists = listOf("Second", "First")))
        fetchAll(libraryEntry(mediaId = 1, customLists = setOf("First")))
        assertEquals(listing(isIn = setOf("First")), entries.title(1).first()?.listing)

        entries.changeListing(1, ListingChange.CustomList("Second", isIn = true))
        entries.changeListing(1, ListingChange.Hidden(true))
        entries.changeListing(1, ListingChange.Private(true))

        assertEquals(
            listing(isIn = setOf("First", "Second")).copy(hidden = true, private = true),
            entries.title(1).first()?.listing,
        )
        assertEquals(
            mapOf(
                PendingField.CUSTOM_LISTS to ("""["First"]""" to """["First","Second"]"""),
                PendingField.HIDDEN_FROM_STATUS_LISTS to ("false" to "true"),
                PendingField.PRIVATE to ("false" to "true"),
            ),
            pendingEdit(1),
        )

        // Another edit leaves the lists as they are.
        entries.writeNotes(1, "Mine")
        entries.changeListing(1, ListingChange.CustomList("First", isIn = false))
        assertEquals(listOf("Second"), database.libraryDao().customListsOf(1).first())

        // Back at what AniList has, there is nothing to send.
        entries.changeListing(1, ListingChange.CustomList("First", isIn = true))
        entries.changeListing(1, ListingChange.CustomList("Second", isIn = false))
        entries.changeListing(1, ListingChange.Hidden(false))
        entries.changeListing(1, ListingChange.Private(false))
        assertEquals(setOf(PendingField.NOTES), pendingEdit(1).keys)
    }

    @Test
    fun theSheetHasOnlyTheListsOfTheMediasType() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1, type = MediaType.MANGA))

        assertEquals(emptyList(), entries.title(1).first()?.listing?.customLists)
    }

    @Test
    fun aRewatchThatProgressFinishesCountsButItsCountIsNotPending() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1).edited { copy(status = MediaListStatus.REPEATING, rewatches = 2) })

        entries.change(1, EntryChange.Progress(12))

        assertEquals(3, entries.title(1).first()?.entry?.rewatches)
        assertEquals(
            setOf(PendingField.STATUS, PendingField.PROGRESS, PendingField.COMPLETED_ON),
            pendingEdit(1).keys,
        )

        entries.change(1, EntryChange.Rewatches(7))
        assertEquals("2" to "7", pendingEdit(1)[PendingField.REWATCHES])
    }

    @Test
    fun changingATitleThatWasRemovedDoesNothing() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))
        actions.remove(1)
        val removed = pendingEdit(1)

        entries.change(1, EntryChange.Progress(5))
        entries.writeNotes(1, "Mine")
        entries.changeListing(1, ListingChange.CustomList("First", isIn = true))

        assertNull(entries.title(1).first()?.entry)
        assertEquals(removed, pendingEdit(1))
    }

    @Test
    fun aScoreIsPendingOnlyOnceItShowsAsAnotherOne() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1).edited { copy(scoreRaw = 73) })
        assertEquals(EntryScore(raw = 73, ScoreFormat.POINT_10), entries.title(1).first()?.score)

        entries.pickScore(1, 7.0)
        entries.pickStatus(1, MediaListStatus.PAUSED, last = null)
        assertEquals(setOf(PendingField.STATUS), pendingEdit(1).keys)
        assertEquals(73, storedEntry(1).scoreRaw)

        entries.pickScore(1, 8.0)
        assertEquals("73" to "80", pendingEdit(1)[PendingField.SCORE_RAW])
        assertEquals(80, entries.title(1).first()?.score?.raw)

        entries.pickScore(1, null)
        assertEquals("73" to "0", pendingEdit(1)[PendingField.SCORE_RAW])
        assertEquals(libraryEntry(mediaId = 1).entry.advancedScores, storedEntry(1).advancedScores)
    }

    @Test
    fun aSectionIsStoredWithTheMeanInTheOrderAniListKnows() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))
        scoreBySection(ScoreFormat.POINT_10_DECIMAL)
        // The entry's own sections, not the list's.
        val sections = listOf(SectionScore("Story", 8.5), SectionScore("Audio", 0.0))
        assertEquals(sections, entries.title(1).first()?.score?.sections)

        entries.pickSectionScore(1, "Audio", 7.0)

        assertEquals(listOf("Story" to 8.5, "Audio" to 7.0), storedEntry(1).advancedScores.toList())
        assertEquals(78, storedEntry(1).scoreRaw)
        assertEquals(setOf(PendingField.SCORE_RAW, PendingField.ADVANCED_SCORES), pendingEdit(1).keys)
    }

    @Test
    fun anEntryWithoutSectionsGetsTheAnimeLists() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1).edited { copy(advancedScores = emptyMap()) })
        assertEquals(emptyList(), entries.title(1).first()?.score?.sections)
        scoreBySection(ScoreFormat.POINT_100)

        entries.pickSectionScore(1, "Visuals", 91.0)

        assertEquals(listOf("Plot" to 0.0, "Visuals" to 91.0), storedEntry(1).advancedScores.toList())
        assertEquals(91, storedEntry(1).scoreRaw)
    }

    @Test
    fun theOverallScoreLeavesTheSectionsAsTheyAre() = runStepTest {
        // Given out of 100, and more than out of 10 can show.
        val given = mapOf("Story" to 85.0, "Audio" to 70.0)
        fetchAll(
            libraryEntry(mediaId = 1).edited { copy(advancedScores = given) },
            libraryEntry(mediaId = 2).edited { copy(advancedScores = emptyMap()) },
        )
        scoreBySection(ScoreFormat.POINT_10_DECIMAL)

        entries.pickScore(1, 3.0)
        entries.pickScore(1, null)
        entries.pickScore(2, 3.0)

        assertEquals(given, storedEntry(1).advancedScores)
        assertEquals(emptyMap(), storedEntry(2).advancedScores)
        assertEquals(setOf(PendingField.SCORE_RAW), pendingEdit(1).keys + pendingEdit(2).keys)
    }

    @Test
    fun scoringATitleThatWasRemovedChangesNothing() = runStepTest {
        fetchAll(libraryEntry(mediaId = 1))
        actions.remove(1)
        val removed = pendingEdit(1)

        entries.pickScore(1, 5.0)
        entries.pickSectionScore(1, "Story", 5.0)

        assertNull(entries.title(1).first()?.score)
        assertEquals(removed, pendingEdit(1))
    }

    private fun listing(isIn: Set<String>) = EntryListing(
        customLists = listOf("Second", "First").map { CustomListChoice(it, it in isIn) },
        hidden = false,
        private = false,
    )

    private suspend fun StepTest.scoreBySection(format: ScoreFormat) = database.viewerWriteDao().replace(
        viewer(id = 7).copy(
            scoreFormat = format,
            advancedScoringEnabled = true,
            advancedScoringSections = listOf("Plot", "Visuals"),
        ),
    )
}
