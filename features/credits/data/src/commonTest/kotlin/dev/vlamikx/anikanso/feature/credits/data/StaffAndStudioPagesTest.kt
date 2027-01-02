// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.UnevenDispatcher
import dev.vlamikx.anikanso.feature.credits.data.ScriptedCreditsRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.credits.domain.PersonPage
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
import dev.vlamikx.anikanso.feature.credits.domain.YearsActive
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days

/** What only staff and studios have, on real Room and the virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class StaffAndStudioPagesTest {

    @Test
    fun oneRequestBringsAStaffMembersInfoAndBothLists() = runCreditsTest {
        visit(PersonKind.STAFF, staff(titles = listOf(work(0, "Music")), characters = listOf(played(1, "Pier"))))

        val page = repository.person(PersonKind.STAFF, STAFF_ID, JAPANESE).first()

        assertEquals(yui, page.person)
        assertEquals(staffInfo, page.info)
        assertEquals(Loaded, page.whole)
        assertEquals(true, page.hasCharacters)
        show(repository.media(PersonKind.STAFF, STAFF_ID, JAPANESE)) {
            assertEquals(listOf(PersonMedia(0, title(0), Part.Staff(listOf("Music")))), items)
        }
        show(repository.characters(STAFF_ID)) {
            assertEquals(listOf(PlayedCharacter(0, character(1), MediaTitle("Pier", null, null))), items)
        }
        assertEquals(listOf<Call>(Call.Person(PersonKind.STAFF, STAFF_ID, Lane.Now, TestStart)), remote.calls)
    }

    @Test
    fun theRolesOnATitleAreJoinedEvenAcrossTwoPages() = runCreditsTest {
        val firstPage = (0..22).map { work(it, "Music") } + work(23, "Director") + work(23, "Script")
        visit(PersonKind.STAFF, staff(firstPage, hasMoreTitles = true))
        remote.enqueueMedia(
            Result.success(
                // The list grew meanwhile, so that the last role of the first page comes again.
                FetchedPage(
                    listOf(work(23, "Script"), work(23, "Storyboard (eps 1, 5)"), work(24, "Music")),
                    hasNextPage = false,
                ),
            ),
        )

        show(repository.media(PersonKind.STAFF, STAFF_ID, JAPANESE)) {
            assertEquals((0..24).toList(), items.map { it.media.id })
            assertEquals((0..24).toList(), items.map { it.position })
            assertEquals(Part.Staff(listOf("Director", "Script", "Storyboard (eps 1, 5)")), items[23].part)
        }
        assertEquals<Call>(Call.Media(PersonKind.STAFF, STAFF_ID, page = 2, Lane.Now), remote.calls.last())
    }

    @Test
    fun aCharacterIsThereOnceWithTheNewestTitle() = runCreditsTest {
        val firstPage = listOf(played(1, "Newest"), played(2, "Newest"), played(1, "Older"))
        visit(PersonKind.STAFF, staff(characters = firstPage, hasMoreCharacters = true))
        remote.enqueueCharacters(
            Result.success(FetchedPage(listOf(played(2, "Oldest"), played(3, "Oldest")), hasNextPage = false)),
        )

        show(repository.characters(STAFF_ID)) {
            assertEquals(
                listOf(1 to "Newest", 2 to "Newest", 3 to "Oldest"),
                items.map { it.character.id to it.title?.romaji },
            )
        }
        assertEquals<Call>(Call.Characters(STAFF_ID, page = 2, Lane.Now), remote.calls.last())
    }

    @Test
    fun aGuestSeesNoCharacterOfAnAdultTitleAlone() = runCreditsTest {
        val parts = listOf(
            played(1, "Hidden", isAdult = true),
            played(2, "Hidden", isAdult = true),
            played(1, "Shown"),
        )
        visit(PersonKind.STAFF, staff(characters = parts))

        show(repository.characters(STAFF_ID)) {
            assertEquals(listOf(1 to "Shown"), items.map { it.character.id to it.title?.romaji })
        }
    }

    /** Their newest titles may all be adult. */
    @Test
    fun charactersBehindAPageOfAdultTitlesAreStillFound() = runCreditsTest {
        val hidden = List(25) { played(it, "Hidden", isAdult = true) }
        visit(PersonKind.STAFF, staff(characters = hidden, hasMoreCharacters = true))
        assertEquals(true, repository.person(PersonKind.STAFF, STAFF_ID, JAPANESE).first().hasCharacters)
        remote.enqueueCharacters(Result.success(FetchedPage(listOf(played(1, "Shown")), hasNextPage = true)))
        remote.enqueueCharacters(Result.success(FetchedPage(hidden, hasNextPage = true)))
        remote.enqueueCharacters(Result.success(FetchedPage(listOf(played(2, "Shown")), hasNextPage = false)))

        show(repository.characters(STAFF_ID)) {
            assertEquals(listOf(1, 2), items.map { it.character.id })
        }
    }

    /** Otherwise their tab comes in after the page. The page is stored at once, but read in parts, in any order. */
    @Test
    fun aPageThatIsThereSaysAtOnceThatItHasCharacters() = runTest {
        val seen = seenOnceLoaded { it.hasCharacters }

        assertEquals(seen.mapValues { listOf(true) }, seen)
    }

    /** The name is read on its own, as any list may have brought it. */
    @Test
    fun aPageThatIsThereHasItsNameAndItsInfoAtOnce() = runTest {
        val seen = seenOnceLoaded { it.person to it.info }

        assertEquals(seen.mapValues { listOf(yui to staffInfo) }, seen)
    }

    /** What [part] was, each time that a page being fetched showed as loaded, by the order in which it was read. */
    private suspend fun <T> TestScope.seenOnceLoaded(part: (PersonPage) -> T): Map<Int, List<T>> =
        (1..SEEDS).associateWith { seed ->
            val pages = mutableListOf<PersonPage>()
            withCredits(UnevenDispatcher(this, seed)) {
                remote.enqueuePerson(Result.success(staff(characters = listOf(played(1, "Pier")))))
                val showing = scope.launch { repository.person(PersonKind.STAFF, STAFF_ID, JAPANESE).toList(pages) }
                scope.testScheduler.advanceUntilIdle()
                showing.cancelAndJoin()
            }
            pages.filter { it.whole == Loaded }.map(part).distinct()
        }

    @Test
    fun whoPlaysNobodyHasNoCharacters() = runCreditsTest {
        visit(PersonKind.STAFF, staff(titles = listOf(work(0, "Music"))))

        assertEquals(false, repository.person(PersonKind.STAFF, STAFF_ID, JAPANESE).first().hasCharacters)
    }

    @Test
    fun aRefreshAsksOnceForAllOfAStaffMembersPage() = runCreditsTest {
        visit(PersonKind.STAFF, staff(titles = listOf(work(0, "Music")), characters = listOf(played(1, "Pier"))))
        remote.enqueuePerson(Result.success(staff(titles = listOf(work(1, "Music")))))
        scope.advanceTimeBy(1.days)

        repository.person(PersonKind.STAFF, STAFF_ID, JAPANESE, refresh = true)
            .first { it.whole == Loaded && !it.hasCharacters }

        assertEquals(2, remote.calls.size)
        show(repository.media(PersonKind.STAFF, STAFF_ID, JAPANESE)) {
            assertEquals(listOf(1), items.map { it.media.id })
        }
    }

    @Test
    fun aStudioFetchesItsFirstPageOnceAndGoesOnFromThere() = runCreditsTest {
        val pier = PersonCard(PersonKind.STUDIO, 7, PersonName(full = "Studio Pier"))
        val first = FetchedPage((0..24).map { FetchedMedia(title(it)) }, hasNextPage = true)
        visit(PersonKind.STUDIO, FetchedPerson(pier, StoredPerson(favourites = 20_194), first))
        remote.enqueueMedia(Result.success(FetchedPage(listOf(FetchedMedia(title(25))), hasNextPage = false)))

        val page = repository.person(PersonKind.STUDIO, 7, JAPANESE).first()
        assertEquals(pier, page.person)
        assertEquals(PersonInfo(favourites = 20_194), page.info)
        assertEquals(Cached.Content(Unit, refreshing = false), page.whole)
        show(repository.media(PersonKind.STUDIO, 7, JAPANESE)) {
            assertEquals((0..25).toList(), items.map { it.media.id })
            assertEquals(Part.Studio, items.first().part)
        }

        val calls = listOf(
            Call.Person(PersonKind.STUDIO, 7, Lane.Now, TestStart),
            Call.Media(PersonKind.STUDIO, 7, page = 2, Lane.Now),
        )
        assertEquals(calls, remote.calls)
    }
}

private const val STAFF_ID = 9

private val yui = PersonCard(PersonKind.STAFF, STAFF_ID, PersonName("Yui"))

private val staffInfo = PersonInfo(
    birthday = PersonDate(1992, 3, 27),
    dateOfDeath = PersonDate(year = 2024),
    yearsActive = YearsActive(2003, 2024),
    homeTown = "Sanmu",
    occupations = listOf("Voice Actor", "Vocalist"),
)

private fun staff(
    titles: List<FetchedMedia> = emptyList(),
    characters: List<FetchedCharacter> = emptyList(),
    hasMoreTitles: Boolean = false,
    hasMoreCharacters: Boolean = false,
) = FetchedPerson(
    card = yui,
    info = StoredPerson(
        birthday = StoredDate(1992, 3, 27),
        dateOfDeath = StoredDate(2024),
        yearsActive = listOf(2003, 2024),
        homeTown = "Sanmu",
        occupations = listOf("Voice Actor", "Vocalist"),
    ),
    media = FetchedPage(titles, hasMoreTitles),
    characters = FetchedPage(characters, hasMoreCharacters),
)

private fun work(mediaId: Int, role: String) = FetchedMedia(title(mediaId), staffRole = role)

private fun played(characterId: Int, title: String, isAdult: Boolean = false) =
    FetchedCharacter(character(characterId), MediaTitle(title, null, null), isAdult)

private fun character(id: Int) = PersonCard(PersonKind.CHARACTER, id, PersonName("Character $id"))

/** How many orders of reading are tried. */
private const val SEEDS = 20
