// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.ExpandButton
import dev.vlamikx.anikanso.core.designsystem.component.LabeledValue
import dev.vlamikx.anikanso.core.designsystem.component.LabeledValues
import dev.vlamikx.anikanso.core.designsystem.component.ValuePart
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.ui.inWords
import dev.vlamikx.anikanso.core.ui.media.inWords
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.media.lengthInWords
import dev.vlamikx.anikanso.feature.media.domain.MediaStudio
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.duration_per_episode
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
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.less_info
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.more_info
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.next_airing_at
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
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.volume_count
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The facts of the title in words, without what AniList doesn't know: first those that people look for and that the top of
 * the page doesn't say, and the others once someone wants them. They can be selected, to copy a title.
 */
@Composable
internal fun InfoCard(
    page: MediaState.Page,
    top: MediaTop,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = firstRows(page, top, onEvent)
    val others = otherRows(page.media, top, onEvent)
    val showsAll = page.unfolded.info || first.isEmpty()
    SectionCard(modifier, title = stringResource(Res.string.info), isExpanded = page.unfolded.info) {
        Column {
            SelectionContainer {
                LabeledValues((if (showsAll) first + others else first).toImmutableList())
            }
            if (first.isNotEmpty() && others.isNotEmpty()) {
                ExpandButton(
                    label = stringResource(if (showsAll) Res.string.less_info else Res.string.more_info),
                    isExpanded = showsAll,
                    onToggle = { onEvent(MediaEvent.InfoToggled) },
                )
            }
        }
    }
}

/** An anime has the Season in place of the date it starts on, which is among the [other rows][otherRows] then. */
@Composable
private fun firstRows(page: MediaState.Page, top: MediaTop, onEvent: (MediaEvent) -> Unit): List<LabeledValue> =
    listOfNotNull(
        row(Res.string.info_next_airing, nextAiring(page)),
        row(
            Res.string.info_volumes,
            page.media.volumes?.let { pluralStringResource(Res.plurals.volume_count, it, it) },
        ),
        row(Res.string.info_season, top.season?.inWords(), onClick = { onEvent(MediaEvent.SeasonClicked) }),
        startDate(top).takeIf { top.season == null },
        row(Res.string.info_source, top.source?.let { stringResource(it.label) }),
        studios(Res.string.info_studios, top.studios, onEvent),
    )

@Composable
private fun otherRows(media: MediaCard, top: MediaTop, onEvent: (MediaEvent) -> Unit): List<LabeledValue> {
    val length = if (media.type == MediaType.ANIME) Res.string.info_episodes else Res.string.info_chapters
    return listOfNotNull(
        // Right below the studios.
        studios(Res.string.info_producers, top.producers, onEvent),
        row(Res.string.info_format, media.format?.let { stringResource(it.label) }),
        row(length, media.lengthInWords()),
        row(Res.string.info_duration, durationInWords(top.duration, isOnlyEpisode = media.episodes == 1)),
        row(Res.string.info_status, media.status?.let { stringResource(it.words(media.type)) }),
        startDate(top).takeIf { top.season != null },
        row(Res.string.info_end_date, top.endDate?.inWords()),
        row(Res.string.info_romaji_title, media.title.romaji),
        row(Res.string.info_english_title, media.title.english),
        row(Res.string.info_native_title, media.title.native),
        // A title can have commas of its own.
        row(Res.string.info_synonyms, top.synonyms.filter { it.isNotBlank() }.joinToString("\n")),
    )
}

@Composable
private fun startDate(top: MediaTop): LabeledValue? = row(Res.string.info_start_date, top.startDate?.inWords())

/** Null without a [value]. */
@Composable
private fun row(label: StringResource, value: String?, onClick: (() -> Unit)? = null): LabeledValue? =
    if (value.isNullOrBlank()) null else LabeledValue(stringResource(label), value, onClick)

/** Each studio opens its own page. */
@Composable
private fun studios(label: StringResource, studios: List<MediaStudio>, onEvent: (MediaEvent) -> Unit): LabeledValue? {
    val named = studios.filter { it.name.isNotBlank() }.ifEmpty { return null }
    return LabeledValue(
        stringResource(label),
        named.map { studio ->
            ValuePart(studio.name) { onEvent(MediaEvent.PersonClicked(PersonKind.STUDIO, studio.id)) }
        }.toImmutableList(),
    )
}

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
