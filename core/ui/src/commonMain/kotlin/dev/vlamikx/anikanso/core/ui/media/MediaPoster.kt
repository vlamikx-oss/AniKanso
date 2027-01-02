// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.IconValue
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.CoverFlight
import dev.vlamikx.anikanso.core.designsystem.motion.rememberCoverDeparture
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.average_score
import dev.vlamikx.anikanso.core.resources.generated.resources.score_percent
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * A title as a poster, for a row that scrolls sideways: the cover, with AniList's average score on it when there is one,
 * and two lines for the title, which is in [titleLanguage], or in a Guest's when that is null.
 * A [label] of up to [labelLines] goes above the title, such as what it is to another one. Where the poster is one of a
 * character's, the [voiceActor] who speaks them there is below the title, with the name in [nameLanguage]. They are apart
 * from the poster for a click, the keyboard and a screen reader, and [onVoiceActorClick] opens them.
 *
 * [status] is the one in the Viewer's Library, and shows as a word on the cover. [contextMenu] is what the poster
 * offers besides, and [longPress] the one of them that a long press does at once.
 *
 * Without [onClick] and a menu the poster does nothing, but the keyboard still reaches it, so that it can walk along
 * the row. In a grid the poster [fills the width][fillsWidth] of its column.
 */
@Composable
fun MediaPoster(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    modifier: Modifier = Modifier,
    label: String? = null,
    labelLines: Int = 1,
    status: MediaListStatus? = null,
    voiceActor: PersonCard? = null,
    nameLanguage: StaffNameLanguage? = null,
    contextMenu: ImmutableList<ContextMenuItem> = persistentListOf(),
    longPress: ContextMenuItem? = null,
    fillsWidth: Boolean = false,
    onVoiceActorClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val departure = rememberCoverDeparture(media.id)
    // On the poster itself: where the window cuts it off, its title may be outside, and it would have no name.
    val name = listOfNotNull(
        label,
        media.title.shownIn(titleLanguage),
        media.weightedScore?.let {
            stringResource(Res.string.average_score, stringResource(Res.string.score_percent, it))
        },
        status?.let { stringResource(it.label(media.type)) },
    ).joinToString()
    Column(modifier.posterWidth(fillsWidth, AniKansoTheme.sizes.posterWidth)) {
        OpenableArea(
            onClick?.let(departure::opening),
            Modifier.semantics { contentDescription = name },
            contextMenu,
            longPress,
            shape = MaterialTheme.shapes.medium,
        ) {
            Poster(
                media = media,
                titleLanguage = titleLanguage,
                label = label?.let { { PosterLabel(it, maxLines = labelLines) } },
                status = status,
                flight = departure.flight,
            )
        }
        voiceActor?.let { VoiceActorRow(it, nameLanguage, onVoiceActorClick) }
    }
}

/**
 * What a [MediaPoster] shows, its width filled, for a tile that does something else than open the title, such as one that
 * is put in order. Neither the keyboard nor a screen reader has it apart from that tile, which gets the title as its name.
 */
@Composable
fun MediaPosterFace(media: MediaCard, titleLanguage: TitleLanguage?, modifier: Modifier = Modifier) {
    // As on the poster: the title may be outside where the window cuts the tile off.
    val name = media.title.shownIn(titleLanguage)
    Box(modifier.fillMaxWidth().semantics { contentDescription = name }) {
        Poster(media = media, titleLanguage = titleLanguage, label = null, status = null, flight = null)
    }
}

@Composable
private fun Poster(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    label: (@Composable () -> Unit)?,
    status: MediaListStatus?,
    flight: CoverFlight?,
) {
    PosterLayout(
        cover = {
            CoverImage(
                image = media.cover(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                shape = MaterialTheme.shapes.medium,
                flight = flight,
            )
            media.weightedScore?.let { AverageScoreBadge(it, Modifier.align(Alignment.BottomStart)) }
            status?.let {
                StatusPill(
                    status = it,
                    type = media.type,
                    modifier = Modifier.align(Alignment.TopEnd).padding(BadgeMargin),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        label = label,
        title = { PosterTitle(media.title.shownIn(titleLanguage)) },
    )
}

/** What a [MediaPoster] leaves room for while its row or its grid is loading. */
@Composable
fun MediaPosterPlaceholder(
    modifier: Modifier = Modifier,
    hasLabel: Boolean = false,
    hasVoiceActor: Boolean = false,
    fillsWidth: Boolean = false,
) {
    Column(modifier.posterWidth(fillsWidth, AniKansoTheme.sizes.posterWidth)) {
        PosterLayout(
            cover = { Placeholder(Modifier.fillMaxSize(), MaterialTheme.shapes.medium) },
            label = if (hasLabel) {
                {
                    PosterLabel(text = "", Modifier.clearAndSetSemantics {})
                    Placeholder(
                        Modifier.padding(top = AniKansoTheme.spacing.extraSmall).size(width = 48.dp, height = 10.dp),
                    )
                }
            } else {
                null
            },
            title = {
                // As tall as a title at any font size, so nothing below moves once the row has loaded.
                PosterTitle(text = "", Modifier.clearAndSetSemantics {})
                Placeholder(
                    Modifier.padding(top = AniKansoTheme.spacing.extraSmall).size(width = 80.dp, height = 12.dp),
                )
            },
        )
        if (hasVoiceActor) VoiceActorPlaceholder()
    }
}

/** As wide as its column in a grid, and [width] in a row. */
internal fun Modifier.posterWidth(fillsWidth: Boolean, width: Dp): Modifier =
    if (fillsWidth) fillMaxWidth() else width(width)

@Composable
private fun PosterLayout(
    cover: @Composable BoxScope.() -> Unit,
    title: @Composable () -> Unit,
    label: (@Composable () -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        Box(Modifier.fillMaxWidth().aspectRatio(COVER_RATIO), content = cover)
        Column {
            if (label != null) Box { label() }
            Box { title() }
        }
    }
}

/** In the colour of the theme to tell it from the title. */
@Composable
private fun PosterLabel(text: String, modifier: Modifier = Modifier, maxLines: Int = 1) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.primary,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** Always two lines tall, so that the posters of a row are all as tall as each other. */
@Composable
private fun PosterTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        minLines = TITLE_LINES,
        maxLines = TITLE_LINES,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** The average of AniList's users, which isn't the Viewer's own score: that one is a `ScoreDisplay`. */
@Composable
private fun AverageScoreBadge(score: Int, modifier: Modifier = Modifier) {
    val value = stringResource(Res.string.score_percent, score)
    Surface(
        modifier = modifier.padding(BadgeMargin),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        IconValue(
            icon = AppIcons.AverageScore,
            value = value,
            hint = stringResource(Res.string.average_score, value),
            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.small, vertical = 2.dp),
            filled = true,
            textStyle = MaterialTheme.typography.labelMedium,
        )
    }
}

/** The width of a poster's cover to its height. */
internal const val COVER_RATIO = 2f / 3f
private const val TITLE_LINES = 2

/** From a badge to the edge of the cover it is on. */
private val BadgeMargin = 6.dp

/**
 * Scored, without a score, adult, with a title too long for its lines, and still loading. All but one are in the
 * Library.
 */
@FormFactorPreviews
@Composable
internal fun MediaPosterPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            WrappingRow(Modifier.padding(AniKansoTheme.spacing.medium)) {
                PreviewItems.forEachIndexed { index, item ->
                    val score = PREVIEW_SCORE.takeIf { index % 2 == 0 || item.media.isAdult }
                    MediaPoster(
                        media = item.media.copy(weightedScore = score),
                        titleLanguage = null,
                        status = item.status.takeIf { index > 0 },
                    )
                }
                MediaPosterPlaceholder()
            }
        }
    }
}

/** With what a title is to another one, and with the voice actor of a character. */
@FormFactorPreviews
@Composable
internal fun MediaPosterLabelPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            val gap = Arrangement.spacedBy(AniKansoTheme.spacing.medium)
            Column(Modifier.padding(AniKansoTheme.spacing.medium), verticalArrangement = gap) {
                Row(horizontalArrangement = gap) {
                    MediaPoster(PreviewItems.first().media, titleLanguage = null, label = "Side story")
                    MediaPosterPlaceholder(hasLabel = true)
                }
                Row(horizontalArrangement = gap) {
                    PreviewPeople.take(2).forEach { person ->
                        MediaPoster(PreviewItems[1].media, titleLanguage = null, label = "Main", voiceActor = person)
                    }
                    MediaPosterPlaceholder(hasLabel = true, hasVoiceActor = true)
                }
            }
        }
    }
}

private const val PREVIEW_SCORE = 87
