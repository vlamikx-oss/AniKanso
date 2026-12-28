// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.RecommendationEdge
import dev.vlamikx.anikanso.core.database.STATS_SECTION
import dev.vlamikx.anikanso.core.database.edge
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.media.data.ScriptedMediaRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaRanking
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import dev.vlamikx.anikanso.feature.media.domain.MediaStats
import dev.vlamikx.anikanso.feature.media.domain.RankingKind
import dev.vlamikx.anikanso.feature.media.domain.RankingPeriod
import dev.vlamikx.anikanso.feature.media.domain.RelatedMedia
import dev.vlamikx.anikanso.feature.media.domain.ScoreCount
import dev.vlamikx.anikanso.feature.media.domain.SectionStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

/** What the page shows further down, on real Room and the virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class MediaSectionsRepositoryTest {

    private val spoken = FetchedCharacter(person(PersonKind.CHARACTER, 1), CharacterRole.MAIN, voiceActor)
    private val fetched = FetchedSections(
        characters = FetchedPage(listOf(spoken), hasNextPage = true),
        // Someone with two roles.
        staff = FetchedPage(listOf("Director", "Music").map { FetchedStaff(director, it) }, hasNextPage = false),
        relations = listOf(relation(2, MediaRelation.SEQUEL)),
        recommendations = FetchedPage(
            listOf(FetchedRecommendation(card.copy(id = 4), rating = 9)),
            hasNextPage = false,
        ),
        stats = StoredStats(
            statuses = mapOf(MediaListStatus.CURRENT to 3, MediaListStatus.DROPPED to 0),
            scores = mapOf(80 to 2, 90 to 1, 10 to 0),
            rankings = listOf(
                StoredRanking(3, RankingKind.RATED, isAllTime = true),
                StoredRanking(2, RankingKind.POPULAR, isAllTime = false, year = 2026),
                StoredRanking(1, RankingKind.POPULAR, isAllTime = false, MediaSeason.FALL, 2026),
                // Of what time, AniList doesn't say.
                StoredRanking(9, RankingKind.RATED, isAllTime = false),
            ),
        ),
    )
    private val shown = MediaSections(
        characters = SectionStart(listOf(MediaCharacter(spoken.card, CharacterRole.MAIN, voiceActor)), hasMore = true),
        staff = SectionStart(listOf(MediaStaff(director, "Director"), MediaStaff(director, "Music"))),
        relations = SectionStart(listOf(RelatedMedia(card.copy(id = 2), MediaRelation.SEQUEL))),
        recommendations = SectionStart(listOf(card.copy(id = 4))),
        stats = MediaStats(
            rankings = listOf(
                MediaRanking(3, RankingKind.RATED, RankingPeriod.AllTime),
                MediaRanking(2, RankingKind.POPULAR, RankingPeriod.OfYear(2026)),
                MediaRanking(1, RankingKind.POPULAR, RankingPeriod.OfSeason(Season(MediaSeason.FALL, 2026))),
            ),
            statuses = mapOf(MediaListStatus.CURRENT to 3),
            // A Guest sees them out of 100.
            scores = listOf(ScoreCount(80.0, 2), ScoreCount(90.0, 1)),
            scoreFormat = ScoreFormat.POINT_100,
        ),
        titleLanguage = TitleLanguage.ROMAJI,
        nameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
    )

    @Test
    fun oneRequestInTheNowLaneFillsAllOfThem() = runSectionsTest {
        val answer = remote.enqueueLateSections()

        repository.sections(card.id, JAPANESE).test {
            assertEquals(Cached.Loading, awaitItem())

            answer.complete(Result.success(fetched))

            awaitUntil(Cached.Content(shown, refreshing = false))
        }
        assertEquals(listOf<Call>(Call.Sections(card.id, JAPANESE, Lane.Now, TestStart)), remote.calls)
        val labels = listOf(
            "characters|adult=0|va=JAPANESE",
            "staff|adult=0",
            "relations|adult=0",
            "recommendations|adult=0",
        )
        for (label in labels) {
            assertEquals(TestStart, database.remoteKeyDao().remoteKey("media:1:$label")?.fetchedAt, label)
        }
        assertEquals(TestStart, database.catalogueDao().mediaSection(card.id, STATS_SECTION).first()?.fetchedAt)
    }

    @Test
    fun aWholeVisitIsTwoRequestsAndAnotherOneInAWeekNone() = runSectionsTest {
        visitBoth()
        assertEquals(2, remote.calls.size)

        scope.advanceTimeBy(7.days - 1.milliseconds)
        repository.sections(card.id, JAPANESE).test {
            assertEquals(Cached.Content(shown, refreshing = false), awaitItem())
            scope.advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aWeekLaterTheyShowWhileTheyAreFetchedAgain() = runSectionsTest {
        visit()
        scope.advanceTimeBy(7.days)
        val answer = remote.enqueueLateSections()

        repository.sections(card.id, JAPANESE).test {
            assertEquals(Cached.Content(shown, refreshing = true), awaitItem())

            answer.complete(Result.success(fetched.copy(relations = emptyList())))

            awaitUntil(Cached.Content(shown.copy(relations = SectionStart(emptyList())), refreshing = false))
        }
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aRefreshAsksAgainHoweverNewTheyAre() = runSectionsTest {
        visit()
        remote.enqueueSections(Result.success(fetched))

        repository.sections(card.id, JAPANESE, refresh = true).first { it is Cached.Content && !it.refreshing }

        assertEquals(2, remote.calls.size)
    }

    @Test
    fun anotherLanguageIsAnotherListOfCharactersAndTheRestStays() = runSectionsTest {
        visit()
        val answer = remote.enqueueLateSections()

        repository.sections(card.id, ENGLISH).test {
            assertEquals(Cached.Content(shown.copy(characters = null), refreshing = true), awaitItem())

            answer.complete(
                Result.success(fetched.copy(characters = FetchedPage(listOf(spoken.copy(voiceActor = null)), false))),
            )

            val silent = listOf(MediaCharacter(spoken.card, CharacterRole.MAIN, voiceActor = null))
            awaitUntil(Cached.Content(shown.copy(characters = SectionStart(silent)), refreshing = false))
        }
        assertEquals(Call.Sections(card.id, ENGLISH, Lane.Now, TestStart), remote.calls.last())

        // The first language is still there.
        assertEquals(Cached.Content(shown, refreshing = false), repository.sections(card.id, JAPANESE).first())
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aFailureKeepsWhatIsStoredAndIsAllThereIsOtherwise() = runSectionsTest {
        val offline = AppError.Network()
        remote.enqueueSections(Result.failure(offline))
        repository.sections(card.id, JAPANESE).test { awaitUntil(Cached.Failed(offline)) }

        visit()
        remote.enqueueSections(Result.failure(offline))
        repository.sections(card.id, JAPANESE, refresh = true).test {
            awaitUntil(Cached.Content(shown, refreshing = false, failure = offline))
        }
    }

    @Test
    fun relationsComeByWhatTheyAreAndThenTheOldestFirst() = runSectionsTest {
        val inOrder = listOf(
            relation(10, MediaRelation.SOURCE),
            relation(11, MediaRelation.ADAPTATION),
            relation(12, MediaRelation.PREQUEL),
            relation(13, MediaRelation.SEQUEL),
            relation(14, MediaRelation.PARENT),
            relation(15, MediaRelation.SIDE_STORY, FetchedDate(2020, 4, 2)),
            relation(16, MediaRelation.SIDE_STORY, FetchedDate(2020, 4, 10)),
            relation(17, MediaRelation.SIDE_STORY, FetchedDate(2020, 11)),
            relation(18, MediaRelation.SIDE_STORY),
            relation(19, MediaRelation.SPIN_OFF),
            relation(20, MediaRelation.ALTERNATIVE),
            relation(21, MediaRelation.SUMMARY),
            relation(22, MediaRelation.COMPILATION),
            relation(23, MediaRelation.CONTAINS),
            relation(24, MediaRelation.CHARACTER),
            relation(25, MediaRelation.OTHER),
        )
        visit(fetched.copy(relations = inOrder.reversed()))

        assertEquals((10..24).toList(), stored()?.relations?.items?.map { it.media.id })
    }

    @Test
    fun eachListShowsItsFirstFifteen() = runSectionsTest {
        val many = List(25) { FetchedCharacter(person(PersonKind.CHARACTER, it), CharacterRole.MAIN, null) }
        visit(fetched.copy(characters = FetchedPage(many, hasNextPage = true)))

        assertEquals((0..14).toList(), stored()?.characters?.items?.map { it.character.id })
    }

    @Test
    fun aListWithMoreThanFifteenItemsSaysSo() = runSectionsTest {
        fun staff(count: Int) = FetchedPage(List(count) { FetchedStaff(director, "Role $it") }, hasNextPage = false)
        visit(fetched.copy(relations = List(16) { relation(10 + it, MediaRelation.OTHER) }, staff = staff(15)))

        assertEquals(listOf(true, false), listOf(stored()?.relations?.hasMore, stored()?.staff?.hasMore))
        assertEquals(15, stored()?.staff?.items?.size)
    }

    @Test
    fun aGuestSeesNoAdultRelation() = runSectionsTest {
        val adult = FetchedRelation(card.copy(id = 3, isAdult = true), MediaRelation.OTHER, FetchedDate())
        visit(fetched.copy(relations = listOf(adult)))

        assertEquals(SectionStart(emptyList()), stored()?.relations)
    }

    @Test
    fun recommendationsKeepAniListsOrderAndTheirVotesAndHideTheAdultOnes() = runSectionsTest {
        val recommended = listOf(30 to 9, 31 to 8, 32 to 8).map { (id, rating) ->
            FetchedRecommendation(card.copy(id = id, isAdult = id == 31), rating)
        }
        visit(fetched.copy(recommendations = FetchedPage(recommended, hasNextPage = false)))

        assertEquals(listOf(30, 32), stored()?.recommendations?.items?.map { it.id })
        val label = "media:1:recommendations|adult=0"
        val rows = database.pagedListDao().starts(listOf(label), count = 100, showAdult = true).first()
        val votes = rows.map { CatalogueItem.Media(card, it.edge).edge(RecommendationEdge.serializer())?.rating }
        assertEquals(listOf<Int?>(9, 8, 8), votes)
    }

    @Test
    fun whatIsNotThereIsEmptyAndNotAskedForAgain() = runSectionsTest {
        visit(
            FetchedSections(
                FetchedPage(emptyList(), false),
                FetchedPage(emptyList(), false),
                emptyList(),
                FetchedPage(emptyList(), false),
                StoredStats(),
            ),
        )

        val none = MediaSections(
            SectionStart(emptyList()),
            SectionStart(emptyList()),
            SectionStart(emptyList()),
            SectionStart(emptyList()),
            MediaStats(),
            shown.titleLanguage,
            shown.nameLanguage,
        )
        assertEquals(none, stored())
        assertEquals(1, remote.calls.size)
        assertNull(database.remoteKeyDao().remoteKey("media:1:staff|adult=0")?.nextPage)
    }

    @Test
    fun theScoresFollowTheViewersFormatWithoutAnotherRequest() = runSectionsTest {
        visit()
        remote.enqueueSections(Result.success(fetched))

        repository.sections(card.id, JAPANESE).test {
            assertEquals(shown.stats, (awaitItem() as Cached.Content).value.stats)

            database.viewerWriteDao().replace(testViewer.copy(scoreFormat = ScoreFormat.POINT_5))

            var latest = awaitItem() as Cached.Content
            while (latest.value.stats?.scoreFormat != ScoreFormat.POINT_5) latest = awaitItem() as Cached.Content
            assertEquals(listOf(ScoreCount(4.0, 2), ScoreCount(5.0, 1)), latest.value.stats?.scores)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, remote.calls.size)
    }

    private fun runSectionsTest(test: suspend SectionsTest.() -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val remote = ScriptedMediaRemoteDataSource(testClock())
        // Whoever sees the sections is on the page, which has the card.
        database.catalogueDao().upsert(media = listOf(card))
        SectionsTest(this, database, remote, MediaRepositoryImpl(remote, database, testClock())).test()
        database.close()
    }

    private inner class SectionsTest(
        val scope: TestScope,
        val database: AppDatabase,
        val remote: ScriptedMediaRemoteDataSource,
        val repository: MediaRepositoryImpl,
    ) {
        /** Scrolls down to the sections for the first time, which fetches and stores [sections]. */
        suspend fun visit(sections: FetchedSections = fetched) {
            remote.enqueueSections(Result.success(sections))
            repository.sections(card.id, JAPANESE).first { it is Cached.Content && !it.refreshing }
        }

        suspend fun visitBoth() {
            remote.enqueueTop(Result.success(FetchedTop(card)))
            repository.page(card.id).first { it is Cached.Content && !it.refreshing }
            visit()
        }

        suspend fun stored(): MediaSections? =
            (repository.sections(card.id, JAPANESE).first() as? Cached.Content)?.value

        suspend fun ReceiveTurbine<Cached<MediaSections>>.awaitUntil(expected: Cached<MediaSections>) {
            var state = awaitItem()
            while (state != expected) state = awaitItem()
        }
    }
}

private val JAPANESE = VoiceActorLanguage.JAPANESE
private val ENGLISH = VoiceActorLanguage.ENGLISH

private fun person(kind: PersonKind, id: Int) = PersonCard(
    kind = kind,
    id = id,
    name = PersonName(first = "First", middle = null, last = "Last $id", full = "First Last $id", native = "名"),
    image = PersonImage(medium = "m$id", large = "l$id"),
)

private val voiceActor = person(PersonKind.STAFF, 5)
private val director = person(PersonKind.STAFF, 6)

private fun relation(id: Int, relation: MediaRelation, startDate: FetchedDate = FetchedDate()) =
    FetchedRelation(card.copy(id = id), relation, startDate)
