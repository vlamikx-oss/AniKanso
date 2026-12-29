// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsPerson
import dev.vlamikx.anikanso.feature.profile.domain.StatsStudio
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats

internal val testViewer = ViewerEntity(
    id = 7,
    name = "Viewer",
    avatarMedium = "m",
    avatarLarge = "l",
    bannerImage = "b",
    siteUrl = "https://anilist.co/user/7",
    titleLanguage = TitleLanguage.ENGLISH,
    staffNameLanguage = StaffNameLanguage.ROMAJI,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_100,
    animeCustomLists = emptyList(),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = emptyList(),
)

/** Stats of [animeTitles] anime with a group in every list, and of no manga. */
internal fun stats(animeTitles: Int, scoreFormat: ScoreFormat = ScoreFormat.POINT_100) = Stats(
    scoreFormat = scoreFormat,
    anime = NoStats.copy(
        titles = animeTitles,
        meanScore = 76.41,
        standardDeviation = 14.7,
        minutesWatched = 78_350,
        episodesWatched = 3_152,
        scores = listOf(group(85)),
        lengths = listOf(group("7-16")),
        statuses = listOf(group(MediaListStatus.CURRENT)),
        formats = listOf(group(MediaFormat.TV)),
        countries = listOf(group("JP")),
        releaseYears = listOf(group(2020)),
        startYears = listOf(group(2021)),
        genres = listOf(group("Drama")),
        tags = listOf(group(StatsTag(1, "Tag", isAdult = true))),
        staff = listOf(group(StatsPerson(2, "Staff", image = "s"))),
        voiceActors = listOf(group(StatsPerson(3, "Voice", image = null))),
        studios = listOf(group(StatsStudio(4, "Studio"))),
    ),
    manga = NoStats,
)

internal fun <Key> group(key: Key) = StatsGroup(key, titles = 2, meanScore = 80.5, amount = 48)

internal val NoStats = TypeStats(
    titles = 0,
    meanScore = 0.0,
    standardDeviation = 0.0,
    minutesWatched = 0,
    episodesWatched = 0,
    chaptersRead = 0,
    volumesRead = 0,
    scores = emptyList(),
    lengths = emptyList(),
    statuses = emptyList(),
    formats = emptyList(),
    countries = emptyList(),
    releaseYears = emptyList(),
    startYears = emptyList(),
    genres = emptyList(),
    tags = emptyList(),
    staff = emptyList(),
    voiceActors = emptyList(),
    studios = emptyList(),
)
