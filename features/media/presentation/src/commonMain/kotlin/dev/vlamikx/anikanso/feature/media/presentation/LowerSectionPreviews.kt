// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.designsystem.theme.CoverTheme
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.media.coverColor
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
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import kotlinx.collections.immutable.persistentListOf

@FormFactorPreviews
@Composable
internal fun LowerSectionsPreview() {
    LowerPreview(LowerContent(PreviewSections, themeSongs = persistentListOf(PreviewThemeSongs.first())))
}

@FormFactorPreviews
@Composable
internal fun LowerSectionsLoadingPreview() {
    LowerPreview(LowerContent())
}

/** In another language of the voice actors, whose characters couldn't be fetched. */
@FormFactorPreviews
@Composable
internal fun LowerSectionsFailedPreview() {
    LowerPreview(LowerContent(PreviewSections.copy(characters = null), LoadFailure.Offline))
}

/** The first openings and endings, with the spoiler hidden. */
@FormFactorPreviews
@Composable
internal fun ThemeSongsPreview() {
    CardPreview { ThemeSongsCard(PreviewThemeSongs, Unfolded(), onEvent = {}) }
}

/** All of them, with the spoiler shown. */
@FormFactorPreviews
@Composable
internal fun ThemeSongsUnfoldedPreview() {
    val unfolded = Unfolded(allThemeSongs = true, spoilerThemeSongs = true)
    CardPreview { ThemeSongsCard(PreviewThemeSongs, unfolded, onEvent = {}) }
}

/** Scores out of 100, stars and smileys, and the words for a manga. */
@FormFactorPreviews
@Composable
internal fun StatsPreview() {
    CardPreview {
        Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
            StatsCard(PreviewStats, MediaType.ANIME, showsPlaceholders = false)
            StatsCard(
                PreviewStats.copy(
                    rankings = emptyList(),
                    statuses = emptyMap(),
                    scores = PreviewStars,
                    scoreFormat = ScoreFormat.POINT_5,
                ),
                MediaType.ANIME,
                showsPlaceholders = false,
            )
            StatsCard(
                MediaStats(
                    statuses = mapOf(MediaListStatus.CURRENT to MANY, MediaListStatus.PLANNING to 1),
                    scores = PreviewSmileys,
                    scoreFormat = ScoreFormat.POINT_3,
                ),
                MediaType.MANGA,
                showsPlaceholders = false,
            )
        }
    }
}

/** Dark is black here, and the card has the colours of a cover. */
@FormFactorPreviews
@Composable
internal fun StatsPureBlackPreview() {
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = true) {
        CoverTheme(PreviewMedia.coverColor()) {
            Surface(Modifier.fillMaxSize()) {
                CenteredPane(Modifier.padding(AniKansoTheme.spacing.medium)) {
                    Column { StatsCard(PreviewStats, MediaType.ANIME, showsPlaceholders = false) }
                }
            }
        }
    }
}

@Composable
private fun LowerPreview(content: LowerContent) {
    CardPreview { LowerSections(content, MediaType.ANIME, rememberScrollState(), onEvent = {}) }
}

private fun previewPerson(kind: PersonKind, first: String, last: String?, hasPicture: Boolean = true) = PersonCard(
    kind = kind,
    id = first.length,
    name = PersonName(first = first, last = last),
    image = if (hasPicture) PersonImage(medium = PREVIEW_URL, large = PREVIEW_URL) else null,
)

/** Titles with a short name, a long one, no score, and an adult one. */
internal val PreviewTitles = listOf(
    PreviewMedia.copy(id = 5, title = MediaTitle("Hoshizora Kissa", null, null)),
    PreviewMedia.copy(id = 6, title = MediaTitle("The Clockmaker Who Mended a Hundred Rainy Afternoons", null, null)),
    PreviewMedia.copy(id = 7, weightedScore = null),
    PreviewMedia.copy(id = 8, title = MediaTitle("Mayonaka", null, null), isAdult = true),
)

private val PreviewVoice = previewPerson(PersonKind.STAFF, "Yui", "Hoshimachida")

internal val PreviewStats = MediaStats(
    rankings = listOf(
        MediaRanking(3, RankingKind.RATED, RankingPeriod.AllTime),
        MediaRanking(12, RankingKind.POPULAR, RankingPeriod.AllTime),
        MediaRanking(1, RankingKind.RATED, RankingPeriod.OfYear(2026)),
        MediaRanking(1, RankingKind.POPULAR, RankingPeriod.OfSeason(Season(MediaSeason.FALL, 2026))),
    ),
    statuses = mapOf(
        MediaListStatus.CURRENT to 57_204,
        MediaListStatus.PLANNING to 31_870,
        MediaListStatus.COMPLETED to 28_410,
        MediaListStatus.DROPPED to 2_116,
        MediaListStatus.PAUSED to 5_712,
    ),
    scores = listOf(212, 140, 310, 480, 1_020, 2_350, 9_800, 21_200, 18_700, 9_900)
        .mapIndexed { index, count -> ScoreCount((index + 1) * 10.0, count) },
)

internal val PreviewSections = MediaSections(
    characters = SectionStart(
        listOf(
            MediaCharacter(previewPerson(PersonKind.CHARACTER, "Minato", "Shiosaki"), CharacterRole.MAIN, PreviewVoice),
            MediaCharacter(previewPerson(PersonKind.CHARACTER, "Orochi", null), CharacterRole.MAIN, voiceActor = null),
            MediaCharacter(
                previewPerson(PersonKind.CHARACTER, "Isolde", "Quillfeather-Montgomery", hasPicture = false),
                CharacterRole.SUPPORTING,
                PreviewVoice,
            ),
            MediaCharacter(previewPerson(PersonKind.CHARACTER, "Poppo", null), CharacterRole.BACKGROUND, PreviewVoice),
        ),
        hasMore = true,
    ),
    staff = listOf("Director", "Key Animation (eps 3, 7)", "Theme Song Performance (OP1, OP2)").map {
        MediaStaff(previewPerson(PersonKind.STAFF, "Harumichi", "Tokunoe"), it)
    }.let { SectionStart(it, hasMore = true) },
    relations = SectionStart(
        listOf(
            RelatedMedia(
                PreviewMedia.copy(id = 2, type = MediaType.MANGA, nextAiringEpisode = null),
                MediaRelation.SOURCE,
            ),
            RelatedMedia(
                PreviewMedia.copy(id = 3, title = MediaTitle("Yūbinkyoku: Mada Todokanai Tegami", null, null)),
                MediaRelation.SIDE_STORY,
            ),
            RelatedMedia(PreviewMedia.copy(id = 4, weightedScore = null, isAdult = true), MediaRelation.OTHER),
        ),
    ),
    recommendations = SectionStart(PreviewTitles, hasMore = true),
    stats = PreviewStats,
    titleLanguage = TitleLanguage.ENGLISH,
    nameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
)

/** A long title and a long number, a song without performers, one without episodes, as of a movie, and a spoiler. */
private val PreviewThemeSongs = listOf(
    previewSong("OP1", "Lantern Parade", "1–12", "The Tidewalkers"),
    previewSong("OP2", "Comet Mail", "13–25"),
    previewSong(
        "ED1",
        "Ame no Ato de, Mou Ichido Dake Kimi no Namae wo Yobu",
        "1–11, 14–25",
        "Kohaku Minase",
        "Orochi",
    ),
    previewSong("ED1-TV", "After the Rain", "12", "Kohaku Minase"),
    previewSong("ED2", "Salt & Starlight", "12", "Postbox Orchestra", isSpoiler = true),
    previewSong("ED3", "Harbour of Paper Boats", "13", "Aoi Tomoshibi"),
    previewSong("ED4", "Tadaima no Uta", null),
    previewSong("ED5", null, "26–"),
)

private fun previewSong(
    slug: String,
    title: String?,
    episodes: String?,
    vararg performers: String,
    isSpoiler: Boolean = false,
) = ThemeSong(slug, title, performers.toList(), episodes, isSpoiler, PREVIEW_URL)

private val PreviewStars = listOf(ScoreCount(2.0, 940), ScoreCount(4.0, 4_120), ScoreCount(5.0, 3_800))

private val PreviewSmileys = listOf(ScoreCount(1.0, 3), ScoreCount(2.0, 41), ScoreCount(3.0, 96))

/** So many that one more person is less than 1%. */
private const val MANY = 310
