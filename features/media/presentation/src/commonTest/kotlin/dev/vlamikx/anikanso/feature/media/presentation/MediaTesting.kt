// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaRanking
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import dev.vlamikx.anikanso.feature.media.domain.MediaStats
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.RankingKind
import dev.vlamikx.anikanso.feature.media.domain.RankingPeriod
import dev.vlamikx.anikanso.feature.media.domain.RelatedMedia
import dev.vlamikx.anikanso.feature.media.domain.ScoreCount
import dev.vlamikx.anikanso.feature.media.domain.SectionStart
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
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

internal val testStats = MediaStats(
    rankings = listOf(
        MediaRanking(3, RankingKind.RATED, RankingPeriod.AllTime),
        MediaRanking(2, RankingKind.POPULAR, RankingPeriod.OfYear(2026)),
        MediaRanking(1, RankingKind.POPULAR, RankingPeriod.OfSeason(Season(MediaSeason.FALL, 2026))),
    ),
    statuses = mapOf(MediaListStatus.CURRENT to 1_500, MediaListStatus.PLANNING to 500),
    scores = listOf(ScoreCount(80.0, 1), ScoreCount(100.0, 1_204)),
)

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
    stats = testStats,
    titleLanguage = TitleLanguage.ENGLISH,
    nameLanguage = StaffNameLanguage.ROMAJI,
)

internal fun testPerson(kind: PersonKind, name: String) = PersonCard(kind, id = 1, PersonName(first = name))

internal fun testSong(slug: String, isSpoiler: Boolean = false) = ThemeSong(
    slug = slug,
    title = "Song of $slug",
    performers = listOf("Band", "Singer"),
    episodes = "1–12",
    isSpoiler = isSpoiler,
    url = "https://animethemes.moe/anime/lantern/$slug",
)
