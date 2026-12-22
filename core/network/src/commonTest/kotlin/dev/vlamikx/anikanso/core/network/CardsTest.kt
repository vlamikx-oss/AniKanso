// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.network.graphql.fragment.CharacterCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StaffCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StudioCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant
import dev.vlamikx.anikanso.core.model.MediaFormat as ModelFormat
import dev.vlamikx.anikanso.core.model.MediaStatus as ModelStatus
import dev.vlamikx.anikanso.core.model.MediaType as ModelType

class CardsTest {

    private val fullMedia = MediaCardFields(
        id = 21,
        type = MediaType.ANIME,
        format = MediaFormat.TV,
        status = MediaStatus.RELEASING,
        isAdult = false,
        title = MediaCardFields.Title(romaji = "ONE PIECE", english = "One Piece", native = "ワンピース"),
        coverImage = MediaCardFields.CoverImage(medium = "m", large = "l", extraLarge = "xl", color = "#e49335"),
        episodes = 12,
        chapters = 34,
        volumes = 5,
        startDate = MediaCardFields.StartDate(year = 1999),
        weightedScore = 87,
        genres = listOf("Action", null, "Comedy"),
        nextAiringEpisode = MediaCardFields.NextAiringEpisode(episode = 1150, airingAt = 1_767_225_600),
    )

    private val emptyMedia = MediaCardFields(
        id = 1,
        type = MediaType.MANGA,
        format = null,
        status = null,
        isAdult = false,
        title = null,
        coverImage = null,
        episodes = null,
        chapters = null,
        volumes = null,
        startDate = null,
        weightedScore = null,
        genres = null,
        nextAiringEpisode = null,
    )

    @Test
    fun aMediaKeepsEveryFieldOfItsCard() {
        val expected = MediaCard(
            id = 21,
            type = ModelType.ANIME,
            format = ModelFormat.TV,
            status = ModelStatus.RELEASING,
            isAdult = false,
            title = MediaTitle(romaji = "ONE PIECE", english = "One Piece", native = "ワンピース"),
            cover = MediaCover(medium = "m", large = "l", extraLarge = "xl", color = "#e49335"),
            episodes = 12,
            chapters = 34,
            volumes = 5,
            startYear = 1999,
            weightedScore = 87,
            genres = listOf("Action", "Comedy"),
            nextAiringEpisode = AiringEpisode(1150, Instant.parse("2026-01-01T00:00:00Z")),
        )

        assertEquals(expected, fullMedia.toMediaCard())
    }

    @Test
    fun whatAniListLeavesOutOfAMediaIsUnknown() {
        val expected = MediaCard(
            id = 1,
            type = ModelType.MANGA,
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

        assertEquals(expected, emptyMedia.toMediaCard())
    }

    @Test
    fun everyTypeFormatAndStatusOfAniListHasItsOwnInTheModel() {
        for (type in MediaType.knownEntries) {
            assertEquals(type.name, fullMedia.copy(type = type).toMediaCard()?.type?.name)
        }
        for (format in MediaFormat.knownEntries) {
            assertEquals(format.name, fullMedia.copy(format = format).toMediaCard()?.format?.name)
        }
        for (status in MediaStatus.knownEntries) {
            assertEquals(status.name, fullMedia.copy(status = status).toMediaCard()?.status?.name)
        }
    }

    @Test
    fun aFormatOrStatusAniListAddsLaterIsUnknown() {
        val card = fullMedia.copy(format = MediaFormat.UNKNOWN__, status = MediaStatus.UNKNOWN__).toMediaCard()

        assertNotNull(card)
        assertNull(card.format)
        assertNull(card.status)
    }

    @Test
    fun aMediaThatIsNeitherAnimeNorMangaHasNoCard() {
        assertNull(fullMedia.copy(type = MediaType.UNKNOWN__).toMediaCard())
        assertNull(fullMedia.copy(type = null).toMediaCard())
    }

    @Test
    fun aMediaAniListDoesNotRateCountsAsAdult() {
        assertEquals(true, fullMedia.copy(isAdult = null).toMediaCard()?.isAdult)
        assertEquals(true, fullMedia.copy(isAdult = true).toMediaCard()?.isAdult)
    }

    @Test
    fun aCharacterAndAStaffMemberKeepTheirNamePartsAndImage() {
        val name = PersonName(first = "Edward", middle = "von", last = "Hohenheim", full = "Full", native = "エドワード")
        val character = CharacterCardFields(
            id = 7,
            name = CharacterCardFields.Name("Edward", "von", "Hohenheim", "Full", "エドワード"),
            image = CharacterCardFields.Image(medium = "m", large = "l"),
        )
        val staff = StaffCardFields(
            id = 7,
            name = StaffCardFields.Name("Edward", "von", "Hohenheim", "Full", "エドワード"),
            image = StaffCardFields.Image(medium = "m", large = "l"),
        )

        assertEquals(PersonCard(PersonKind.CHARACTER, 7, name, PersonImage("m", "l")), character.toPersonCard())
        assertEquals(PersonCard(PersonKind.STAFF, 7, name, PersonImage("m", "l")), staff.toPersonCard())
    }

    @Test
    fun aPersonWithoutANameOrImageStillHasACard() {
        assertEquals(
            PersonCard(PersonKind.CHARACTER, 7, PersonName()),
            CharacterCardFields(id = 7, name = null, image = null).toPersonCard(),
        )
        assertEquals(
            PersonCard(PersonKind.STAFF, 7, PersonName()),
            StaffCardFields(id = 7, name = null, image = null).toPersonCard(),
        )
    }

    @Test
    fun aStudioHasItsNameAlone() {
        assertEquals(
            PersonCard(PersonKind.STUDIO, 2, PersonName(full = "Kyoto Animation")),
            StudioCardFields(id = 2, name = "Kyoto Animation").toPersonCard(),
        )
    }
}
