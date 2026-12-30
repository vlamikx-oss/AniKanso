// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats
import dev.vlamikx.anikanso.feature.profile.domain.inOverviewOrder

@FormFactorPreviews
@Composable
internal fun StatsAnimePreview() {
    StatsPreview(StatsState.Viewer(MediaType.ANIME, overview = PreviewAnimeOverview))
}

@FormFactorPreviews
@Composable
internal fun StatsMangaPreview() {
    StatsPreview(StatsState.Viewer(MediaType.MANGA, overview = PreviewMangaOverview))
}

@FormFactorPreviews
@Composable
internal fun StatsSmileysPreview() {
    val overview = PreviewAnimeOverview.copy(
        stats = PreviewAnimeOverview.stats.copy(scores = PreviewSmileys),
        bucketFormat = ScoreFormat.POINT_3,
        scoreFormat = ScoreFormat.POINT_3,
    )
    StatsPreview(StatsState.Viewer(MediaType.ANIME, overview = overview))
}

@FormFactorPreviews
@Composable
internal fun StatsLoadingPreview() {
    StatsPreview(StatsState.Viewer(MediaType.ANIME))
}

@FormFactorPreviews
@Composable
internal fun StatsEmptyPreview() {
    StatsPreview(StatsState.Viewer(MediaType.MANGA, overview = OverviewContent.Empty))
}

@FormFactorPreviews
@Composable
internal fun StatsFailedPreview() {
    StatsPreview(StatsState.Viewer(MediaType.ANIME, overview = OverviewContent.Failed(LoadFailure.Offline)))
}

@FormFactorPreviews
@Composable
internal fun StatsLapsedPreview() {
    StatsPreview(StatsState.Viewer(MediaType.ANIME, lapsed = true, overview = PreviewAnimeOverview))
}

@FormFactorPreviews
@Composable
internal fun StatsGuestPreview() {
    StatsPreview(StatsState.Guest(MediaType.ANIME))
}

@Composable
internal fun StatsPreview(state: StatsState) {
    AniKansoPreview { StatsScreen(state = state, onEvent = {}) }
}

private fun <Key> group(key: Key, titles: Int, meanScore: Double = 80.0, amount: Int = titles * MINUTES_EACH) =
    StatsGroup(key, titles, meanScore, amount)

private val PreviewAnimeStats = TypeStats(
    titles = 23,
    meanScore = 80.2,
    standardDeviation = 14.1,
    minutesWatched = 71_136,
    episodesWatched = 2_919,
    chaptersRead = 0,
    volumesRead = 0,
    scores = listOf(45 to 1, 65 to 1, 70 to 2, 75 to 1, 80 to 2, 85 to 2, 90 to 3, 95 to 1, 100 to 1)
        .map { (score, titles) -> group(score, titles, score.toDouble()) },
    lengths = listOf("1" to 2, "7-16" to 10, "17-28" to 5, "29-55" to 1, "56-100" to 1, "101+" to 4)
        .map { (length, titles) -> group(length, titles) },
    statuses = listOf(
        group(MediaListStatus.CURRENT, 11),
        group(MediaListStatus.REPEATING, 1),
        group(MediaListStatus.PLANNING, 4, meanScore = 0.0),
        group(MediaListStatus.COMPLETED, 5),
        group(MediaListStatus.PAUSED, 1),
        group(MediaListStatus.DROPPED, 1, meanScore = 45.0),
    ),
    formats = listOf(group(MediaFormat.TV, 22), group(MediaFormat.MOVIE, 1)),
    countries = listOf(group("JP", 21), group("CN", 2)),
    releaseYears = listOf(1998 to 1, 1999 to 1, 2004 to 1, 2006 to 1, 2009 to 2, 2011 to 1, 2013 to 2, 2014 to 1)
        .plus(listOf(2016 to 1, 2017 to 1, 2019 to 1, 2022 to 2, 2023 to 3, 2026 to 5))
        .map { (year, titles) -> group(year, titles) },
    startYears = listOf(2021 to 3, 2023 to 4, 2024 to 2, 2025 to 5, 2026 to 9)
        .map { (year, titles) -> group(year, titles) },
    genres = emptyList(),
    tags = emptyList(),
    staff = emptyList(),
    voiceActors = emptyList(),
    studios = emptyList(),
).inOverviewOrder()

internal val PreviewAnimeOverview =
    OverviewContent.Loaded(PreviewAnimeStats, ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10_DECIMAL)

private val PreviewSmileys = listOf(group(2, titles = 1, meanScore = 45.0), group(3, titles = 13))

/** Scored in stars. */
internal val PreviewMangaOverview = OverviewContent.Loaded(
    stats = PreviewAnimeStats.copy(
        titles = 10,
        meanScore = 90.0,
        chaptersRead = 2_395,
        volumesRead = 214,
        scores = listOf(group(4, 3), group(5, 5, meanScore = 95.0)),
        lengths = listOf("26-50" to 1, "51-100" to 2, "101-200" to 4, "201+" to 3).map { (length, titles) ->
            group(length, titles)
        },
        formats = listOf(group(MediaFormat.MANGA, 8), group(MediaFormat.NOVEL, 1), group(MediaFormat.ONE_SHOT, 1)),
        countries = listOf(group("JP", 7), group("KR", 3)),
    ).inOverviewOrder(),
    bucketFormat = ScoreFormat.POINT_5,
    scoreFormat = ScoreFormat.POINT_5,
)

/** What each title of a group took, where a preview does not say. */
private const val MINUTES_EACH = 300
