// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class CatalogueDaoTest {

    @Test
    fun aMediaCardComesBackAsItWasStored() = runCatalogueTest { dao ->
        dao.upsert(media = listOf(fullMedia, emptyMedia))

        assertEquals(fullMedia, dao.media(fullMedia.id, showAdult = false).first()?.toCard())
        assertEquals(emptyMedia, dao.media(emptyMedia.id, showAdult = false).first()?.toCard())
    }

    @Test
    fun aNewerCardReplacesEveryFieldOfTheOldOne() = runCatalogueTest { dao ->
        val newer = emptyMedia.copy(id = fullMedia.id)

        dao.upsert(media = listOf(fullMedia))
        dao.upsert(media = listOf(newer))

        assertEquals(newer, dao.media(fullMedia.id, showAdult = false).first()?.toCard())
    }

    @Test
    fun aCardThatAResponseHasTwiceIsStoredOnce() = runCatalogueTest { dao ->
        dao.upsert(media = listOf(emptyMedia, emptyMedia.copy(episodes = 12)))

        assertEquals(12, dao.media(emptyMedia.id, showAdult = false).first()?.episodes)
    }

    @Test
    fun anAdultMediaShowsOnlyWithAdultContentOn() = runCatalogueTest { dao ->
        val adult = fullMedia.copy(isAdult = true)
        dao.upsert(media = listOf(adult))

        assertNull(dao.media(adult.id, showAdult = false).first())
        assertEquals(adult, dao.media(adult.id, showAdult = true).first()?.toCard())
    }

    @Test
    fun theSameIdIsAnotherPersonInEachKind() = runCatalogueTest { dao ->
        val people = PersonKind.entries.map { PersonCard(it, id = 1, name = PersonName(full = "The $it")) }
        dao.upsert(people = people)

        for (person in people) assertEquals(person, dao.person(person.kind, id = 1).first()?.toCard())
    }

    @Test
    fun anEmptyMiddleNameIsStoredAsNone() = runCatalogueTest { dao ->
        val name = PersonName(first = "Hayao", middle = "", last = "Miyazaki", full = "Hayao Miyazaki", native = "宮崎駿")
        val staff = PersonCard(PersonKind.STAFF, id = 1, name, PersonImage(medium = "m", large = "l"))
        dao.upsert(people = listOf(staff))

        assertEquals(
            staff.copy(name = name.copy(middle = null)),
            dao.person(PersonKind.STAFF, id = 1).first()?.toCard(),
        )
    }

    @Test
    fun aStudioFillsItsFullNameAlone() = runCatalogueTest { dao ->
        val name = PersonName(first = "Kyoto", middle = "x", last = "Animation", full = "Kyoto Animation", native = "x")
        dao.upsert(people = listOf(PersonCard(PersonKind.STUDIO, id = 2, name, PersonImage("m", "l"))))

        assertEquals(
            PersonCard(PersonKind.STUDIO, id = 2, PersonName(full = "Kyoto Animation")),
            dao.person(PersonKind.STUDIO, id = 2).first()?.toCard(),
        )
    }

    @Test
    fun theDetailsComeBackWithTheCardTheyCameWith() = runCatalogueTest { dao ->
        val sparse = emptyDetail
        dao.upsertDetail(fullMedia, fullDetail)
        dao.upsertDetail(emptyMedia, sparse)

        assertEquals(
            MediaWithDetail(fullMedia.toEntity(), fullDetail),
            dao.mediaWithDetail(fullMedia.id, showAdult = false).first(),
        )
        assertEquals(sparse, dao.mediaWithDetail(emptyMedia.id, showAdult = false).first()?.detail)
    }

    @Test
    fun aListsNewerCardKeepsTheDetails() = runCatalogueTest { dao ->
        val newer = fullMedia.copy(weightedScore = 88)
        dao.upsertDetail(fullMedia, fullDetail)
        dao.upsert(media = listOf(newer))

        assertEquals(
            MediaWithDetail(newer.toEntity(), fullDetail),
            dao.mediaWithDetail(fullMedia.id, showAdult = false).first(),
        )
    }

    @Test
    fun aCardAloneHasNoDetailsYet() = runCatalogueTest { dao ->
        dao.upsert(media = listOf(fullMedia))
        dao.stampOpened(fullMedia.id, TestStart)

        assertEquals(
            MediaWithDetail(fullMedia.toEntity(), detail = null),
            dao.mediaWithDetail(fullMedia.id, showAdult = false).first(),
        )
    }

    @Test
    fun theDetailsOfAnAdultMediaShowOnlyWithAdultContentOn() = runCatalogueTest { dao ->
        assertNull(dao.isAdult(fullMedia.id).first())
        dao.upsertDetail(fullMedia.copy(isAdult = true), fullDetail)

        assertNull(dao.mediaWithDetail(fullMedia.id, showAdult = false).first())
        assertEquals(fullDetail, dao.mediaWithDetail(fullMedia.id, showAdult = true).first()?.detail)
        assertEquals(true, dao.isAdult(fullMedia.id).first())
    }

    @Test
    fun openingAPageStampsItsMediaAlone() = runCatalogueTest { dao ->
        val other = emptyDetail
        dao.upsertDetail(fullMedia, fullDetail)
        dao.upsertDetail(emptyMedia, other)

        dao.stampOpened(fullMedia.id, TestStart + 5.days)

        assertEquals(
            fullDetail.copy(lastOpenedAt = TestStart + 5.days),
            dao.mediaWithDetail(fullMedia.id, showAdult = false).first()?.detail,
        )
        assertEquals(other, dao.mediaWithDetail(emptyMedia.id, showAdult = false).first()?.detail)
    }

    private fun runCatalogueTest(test: suspend TestScope.(CatalogueDao) -> Unit) = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        test(database.catalogueDao())
        database.close()
    }
}

internal val fullMedia = MediaCard(
    id = 21,
    type = MediaType.ANIME,
    format = MediaFormat.TV,
    status = MediaStatus.RELEASING,
    isAdult = false,
    title = MediaTitle(romaji = "ONE PIECE", english = "One Piece", native = "ワンピース"),
    cover = MediaCover(medium = "m", large = "l", extraLarge = "xl", color = "#e49335"),
    episodes = 12,
    chapters = 34,
    volumes = 5,
    startYear = 1999,
    weightedScore = 87,
    genres = listOf("Action", "Sci-Fi, \"quoted\""),
    nextAiringEpisode = AiringEpisode(1150, Instant.parse("2026-01-18T14:15:00Z")),
)

internal val emptyMedia = MediaCard(
    id = 1,
    type = MediaType.MANGA,
    format = null,
    status = null,
    isAdult = false,
    title = MediaTitle(romaji = null, english = null, native = null),
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
    episodes = null,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)

/** The details of [fullMedia]. */
internal val fullDetail = MediaDetailEntity(
    mediaId = fullMedia.id,
    synonyms = listOf("OP", "Synonym, \"quoted\""),
    bannerImage = "b",
    description = "<b>Gold</b> Roger",
    startYear = 1999,
    startMonth = 10,
    startDay = 20,
    endYear = 2030,
    endMonth = 12,
    endDay = 31,
    season = MediaSeason.FALL,
    seasonYear = 1999,
    duration = 24,
    source = MediaSource.MANGA,
    meanScore = 88,
    popularity = 650_000,
    favourites = 90_000,
    isFavouriteBlocked = true,
    trailerId = "t",
    trailerSite = "youtube",
    trailerThumbnail = "https://example.com/t.jpg",
    genres = listOf("Action"),
    tags = listOf(StoredTag(1, "Pirates", rank = 97, "About pirates", true, isGeneralSpoiler = true, isAdult = true)),
    studios = listOf(StoredStudio(18, "Toei Animation", isMain = true, isAnimationStudio = true)),
    externalLinks = listOf(
        StoredLink("https://example.com", "Site", isStreaming = true, "Japanese", isDisabled = true),
    ),
    fetchedAt = TestStart,
    lastOpenedAt = TestStart,
)

/** Details of which AniList knows nothing. */
internal val emptyDetail = MediaDetailEntity(
    mediaId = emptyMedia.id,
    synonyms = emptyList(),
    bannerImage = null,
    description = null,
    startYear = null,
    startMonth = null,
    startDay = null,
    endYear = null,
    endMonth = null,
    endDay = null,
    season = null,
    seasonYear = null,
    duration = null,
    source = null,
    meanScore = null,
    popularity = null,
    favourites = null,
    isFavouriteBlocked = false,
    trailerId = null,
    trailerSite = null,
    trailerThumbnail = null,
    genres = emptyList(),
    tags = emptyList(),
    studios = emptyList(),
    externalLinks = emptyList(),
    fetchedAt = TestStart,
    lastOpenedAt = TestStart,
)
