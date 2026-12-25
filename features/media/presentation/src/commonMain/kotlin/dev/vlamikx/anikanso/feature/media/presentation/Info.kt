// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.LabeledValue
import dev.vlamikx.anikanso.core.designsystem.component.LabeledValues
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.ui.inWords
import dev.vlamikx.anikanso.core.ui.media.inWords
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.media.lengthInWords
import dev.vlamikx.anikanso.feature.media.domain.MediaTag
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.duration_per_episode
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.hide_spoiler_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_chapters
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_duration
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_end_date
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_english_title
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_episodes
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_format
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_native_title
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_next_airing
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_producers
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_romaji_title
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_season
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_source
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_start_date
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_status
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_studios
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_synonyms
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.info_volumes
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.less
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.more
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.next_airing_at
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_spoiler_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_anime
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_comic
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_doujinshi
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_game
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_light_novel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_live_action
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_manga
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_multimedia_project
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_novel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_original
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_other
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_picture_book
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_video_game
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_visual_novel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.source_web_novel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.tag_with_rank
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.volume_count
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The facts of the title in words, without what AniList doesn't know, and its tags. */
@Composable
internal fun InfoCard(
    page: MediaState.Page,
    top: MediaTop,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(modifier, title = stringResource(Res.string.info)) {
        LabeledValues(infoRows(page, top, onOpenSeason = { onEvent(MediaEvent.SeasonClicked) }))
        if (top.tags.isNotEmpty()) Tags(top.tags, page.unfolded, onEvent)
    }
}

@Composable
private fun infoRows(page: MediaState.Page, top: MediaTop, onOpenSeason: () -> Unit): ImmutableList<LabeledValue> {
    val media = page.media
    val isAnime = media.type == MediaType.ANIME
    val length = if (isAnime) Res.string.info_episodes else Res.string.info_chapters
    return listOfNotNull(
        row(Res.string.info_format, media.format?.let { stringResource(it.label) }),
        row(length, media.lengthInWords()),
        row(Res.string.info_volumes, media.volumes?.let { pluralStringResource(Res.plurals.volume_count, it, it) }),
        row(Res.string.info_duration, durationInWords(top.duration, isOnlyEpisode = media.episodes == 1)),
        row(Res.string.info_status, media.status?.let { stringResource(it.words(media.type)) }),
        row(Res.string.info_next_airing, nextAiring(page)),
        row(Res.string.info_start_date, top.startDate?.inWords()),
        row(Res.string.info_end_date, top.endDate?.inWords()),
        row(Res.string.info_season, top.season?.takeIf { isAnime }?.inWords(), onOpenSeason),
        row(Res.string.info_studios, top.studios.inOneLine()),
        row(Res.string.info_producers, top.producers.inOneLine()),
        row(Res.string.info_source, top.source?.let { stringResource(it.label) }),
        row(Res.string.info_romaji_title, media.title.romaji),
        row(Res.string.info_english_title, media.title.english),
        row(Res.string.info_native_title, media.title.native),
        row(Res.string.info_synonyms, top.synonyms.inOneLine()),
    ).toImmutableList()
}

/** Null without a [value]. */
@Composable
private fun row(label: StringResource, value: String?, onClick: (() -> Unit)? = null): LabeledValue? =
    if (value.isNullOrBlank()) null else LabeledValue(stringResource(label), value, onClick)

private fun List<String>.inOneLine(): String = filter { it.isNotBlank() }.joinToString(", ")

@Composable
private fun durationInWords(minutes: Int?, isOnlyEpisode: Boolean): String? {
    val duration = durationText(minutes ?: return null)
    return if (isOnlyEpisode) duration else stringResource(Res.string.duration_per_episode, duration)
}

/** Where and when the device is. One that has aired since the page was fetched is no longer the next. */
@Composable
private fun nextAiring(page: MediaState.Page): String? {
    val next = page.media.nextAiringEpisode?.takeIf { it.airingAt > page.now } ?: return null
    val local = next.airingAt.toLocalDateTime(page.timeZone)
    val date = PartialDate(local.year, local.month.number, local.day)
    return stringResource(Res.string.next_airing_at, next.episode, date.inWords(), local.time.inWords())
}

/** The first [TAGS_AT_FIRST] tags, or all, and the ones that give something away only once someone wants them. */
@Composable
private fun Tags(tags: List<MediaTag>, unfolded: Unfolded, onEvent: (MediaEvent) -> Unit) {
    val (spoilers, others) = tags.partition { it.isSpoiler }
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        if (others.isNotEmpty()) {
            ChipLines {
                TagChips(if (unfolded.allTags) others else others.take(TAGS_AT_FIRST), onEvent)
                if (others.size > TAGS_AT_FIRST) {
                    TonalChip(
                        label = stringResource(if (unfolded.allTags) Res.string.less else Res.string.more),
                        onClick = { onEvent(MediaEvent.AllTagsToggled) },
                        isToggle = true,
                    )
                }
            }
        }
        if (spoilers.isNotEmpty()) {
            ChipLines {
                if (unfolded.spoilerTags) TagChips(spoilers, onEvent)
                TonalChip(
                    label = if (unfolded.spoilerTags) {
                        stringResource(Res.string.hide_spoiler_tags)
                    } else {
                        pluralStringResource(Res.plurals.show_spoiler_tags, spoilers.size, spoilers.size)
                    },
                    onClick = { onEvent(MediaEvent.SpoilerTagsToggled) },
                    isToggle = true,
                )
            }
        }
    }
}

@Composable
private fun TagChips(tags: List<MediaTag>, onEvent: (MediaEvent) -> Unit) = tags.forEach { tag ->
    val rank = tag.rank
    val label = if (rank == null) tag.name else stringResource(Res.string.tag_with_rank, tag.name, rank)
    val chip = @Composable { TonalChip(label, onClick = { onEvent(MediaEvent.TagClicked(tag.name)) }) }
    val description = tag.description
    if (description.isNullOrBlank()) chip() else Tooltip(description, content = chip)
}

private val MediaSource.label: StringResource
    get() = when (this) {
        MediaSource.ORIGINAL -> Res.string.source_original
        MediaSource.MANGA -> Res.string.source_manga
        MediaSource.LIGHT_NOVEL -> Res.string.source_light_novel
        MediaSource.VISUAL_NOVEL -> Res.string.source_visual_novel
        MediaSource.VIDEO_GAME -> Res.string.source_video_game
        MediaSource.OTHER -> Res.string.source_other
        MediaSource.NOVEL -> Res.string.source_novel
        MediaSource.DOUJINSHI -> Res.string.source_doujinshi
        MediaSource.ANIME -> Res.string.source_anime
        MediaSource.WEB_NOVEL -> Res.string.source_web_novel
        MediaSource.LIVE_ACTION -> Res.string.source_live_action
        MediaSource.GAME -> Res.string.source_game
        MediaSource.COMIC -> Res.string.source_comic
        MediaSource.MULTIMEDIA_PROJECT -> Res.string.source_multimedia_project
        MediaSource.PICTURE_BOOK -> Res.string.source_picture_book
    }

private const val TAGS_AT_FIRST = 10
