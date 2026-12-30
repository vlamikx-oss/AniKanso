// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats
import dev.vlamikx.anikanso.feature.profile.domain.inOverviewOrder

internal val testViewer = ProfileViewer(
    name = "Viewer",
    avatarMedium = null,
    avatarLarge = null,
    bannerImage = null,
    siteUrl = "https://anilist.co/user/7",
    scoreFormat = ScoreFormat.POINT_10_DECIMAL,
)

/** Stats of 23 anime and 10 manga, whose totals are [testTotals]. */
internal val testStats = Stats(
    scoreFormat = testViewer.scoreFormat,
    anime = typeStats(titles = 23, meanScore = 80.2, minutesWatched = 71_136),
    manga = typeStats(titles = 10, meanScore = 90.0, chaptersRead = 2_395),
)

internal val testTotals = StatsContent.Loaded(
    anime = Totals(titles = 23, amount = 71_136, meanScore = 80.2),
    manga = Totals(titles = 10, amount = 2_395, meanScore = 90.0),
)

/** The Overview of the anime of [testStats]. */
internal val testOverview = OverviewContent.Loaded(
    stats = testStats.anime.inOverviewOrder(),
    bucketFormat = testStats.scoreFormat,
    scoreFormat = testViewer.scoreFormat,
)

private fun typeStats(titles: Int, meanScore: Double, minutesWatched: Int = 0, chaptersRead: Int = 0) = TypeStats(
    titles = titles,
    meanScore = meanScore,
    standardDeviation = 0.0,
    minutesWatched = minutesWatched,
    episodesWatched = 0,
    chaptersRead = chaptersRead,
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
