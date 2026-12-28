// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.RelatedMedia
import dev.vlamikx.anikanso.feature.media.domain.SectionStart
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

internal val testMedia = MediaCard(
    id = 7,
    type = MediaType.ANIME,
    format = MediaFormat.TV,
    status = MediaStatus.RELEASING,
    isAdult = false,
    title = MediaTitle(romaji = "Tomoshibi", english = "Lantern", native = "灯火"),
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = "#1a78bb"),
    episodes = 12,
    chapters = null,
    volumes = null,
    startYear = 2026,
    weightedScore = 84,
    genres = emptyList(),
    nextAiringEpisode = AiringEpisode(episode = 7, airingAt = TestStart + 2.days + 4.hours),
)

internal val testTop =
    MediaTop(bannerImage = null, duration = 24, meanScore = 85, popularity = 125_312, favourites = 3_649)

internal val testSections = MediaSections(
    characters = SectionStart(
        listOf(
            MediaCharacter(
                testPerson(PersonKind.CHARACTER, "Mia"),
                CharacterRole.MAIN,
                testPerson(PersonKind.STAFF, "Yui"),
            ),
            MediaCharacter(testPerson(PersonKind.CHARACTER, "Tom"), CharacterRole.SUPPORTING, voiceActor = null),
        ),
    ),
    staff = SectionStart(listOf("Director", "Music").map { MediaStaff(testPerson(PersonKind.STAFF, "Ken"), it) }),
    relations = SectionStart(
        listOf(
            RelatedMedia(
                testMedia.copy(
                    id = 8,
                    title = MediaTitle(romaji = "Tomoshibi 2", english = "Lantern 2", native = null),
                ),
                MediaRelation.SEQUEL,
            ),
        ),
    ),
    recommendations = SectionStart(
        listOf(testMedia.copy(id = 9, title = MediaTitle(romaji = "Yoru", english = "Night", native = null))),
    ),
    titleLanguage = TitleLanguage.ENGLISH,
    nameLanguage = StaffNameLanguage.ROMAJI,
)

internal fun testPerson(kind: PersonKind, name: String) = PersonCard(kind, id = 1, PersonName(first = name))
