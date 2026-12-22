// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.IconValue
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.average_score
import dev.vlamikx.anikanso.core.resources.generated.resources.score_percent
import org.jetbrains.compose.resources.stringResource

/**
 * A title as a poster, for a row that scrolls sideways: the cover, with AniList's average score on it when there is one,
 * and two lines for the title, which is in [titleLanguage], or in a Guest's when that is null.
 *
 * Without [onClick] the poster does nothing, but the keyboard still reaches it, so that it can walk along the row.
 */
@Composable
fun MediaPoster(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    if (onClick != null) {
        ClickableSurface(onClick, modifier) { Poster(media, titleLanguage) }
    } else {
        val interactions = remember { MutableInteractionSource() }
        Box(
            modifier
                .focusable(interactionSource = interactions)
                .indication(interactions, ripple())
                .semantics(mergeDescendants = true) {},
        ) { Poster(media, titleLanguage) }
    }
}

@Composable
private fun Poster(media: MediaCard, titleLanguage: TitleLanguage?) {
    PosterLayout(
        cover = {
            CoverImage(media.cover(), contentDescription = null, Modifier.fillMaxSize(), MaterialTheme.shapes.medium)
            media.weightedScore?.let { AverageScoreBadge(it, Modifier.align(Alignment.BottomStart)) }
        },
        title = { PosterTitle(media.title.shownIn(titleLanguage)) },
    )
}

/** What a [MediaPoster] leaves room for while its row is loading. */
@Composable
fun MediaPosterPlaceholder(modifier: Modifier = Modifier) {
    PosterLayout(
        modifier = modifier,
        cover = { Placeholder(Modifier.fillMaxSize(), MaterialTheme.shapes.medium) },
        title = {
            // As tall as a title at any font size, so nothing below moves once the row has loaded.
            PosterTitle(text = "", Modifier.clearAndSetSemantics {})
            Placeholder(Modifier.padding(top = AniKansoTheme.spacing.extraSmall).size(width = 80.dp, height = 12.dp))
        },
    )
}

@Composable
private fun PosterLayout(
    cover: @Composable BoxScope.() -> Unit,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.width(AniKansoTheme.sizes.posterWidth),
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(COVER_RATIO), content = cover)
        Box { title() }
    }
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
        modifier = modifier.padding(6.dp),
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

private const val COVER_RATIO = 2f / 3f
private const val TITLE_LINES = 2

/** Scored, without a score, adult, with a title too long for its lines, and still loading. */
@FormFactorPreviews
@Composable
internal fun MediaPosterPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            WrappingRow(Modifier.padding(AniKansoTheme.spacing.medium)) {
                PreviewItems.forEachIndexed { index, item ->
                    val score = PREVIEW_SCORE.takeIf { index % 2 == 0 || item.media.isAdult }
                    MediaPoster(item.media.copy(weightedScore = score), titleLanguage = null)
                }
                MediaPosterPlaceholder()
            }
        }
    }
}

private const val PREVIEW_SCORE = 87
