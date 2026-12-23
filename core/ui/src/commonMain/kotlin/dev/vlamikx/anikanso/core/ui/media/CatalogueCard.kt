// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.IconValue
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.progressTotal
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.average_score
import dev.vlamikx.anikanso.core.resources.generated.resources.chapter_count
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_count
import dev.vlamikx.anikanso.core.resources.generated.resources.rank
import dev.vlamikx.anikanso.core.resources.generated.resources.score_percent
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A title of a list that is AniList's rather than the Viewer's, such as a Chart, in the device's list [layout].
 *
 * Standard is a card: the cover, the title in [titleLanguage], or in a Guest's when that is null, its format, year and
 * length, up to three genres, and AniList's average score. Compact is a line, without the length and the genres. What
 * AniList doesn't know is left out. [rank] is the title's place in a list that is a ranking, and shows as "#1".
 *
 * Without [onClick] it does nothing, but the keyboard still reaches it, so that it can walk through the list.
 */
@Composable
fun CatalogueCard(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    layout: ListLayout,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    onClick: (() -> Unit)? = null,
) {
    when (layout) {
        ListLayout.Standard -> Card(modifier) {
            OpenableArea(onClick) { StandardContent(media, titleLanguage, rank) }
        }

        ListLayout.Compact -> OpenableArea(onClick, modifier) { CompactContent(media, titleLanguage, rank) }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        content = content,
    )
}

@Composable
private fun StandardContent(media: MediaCard, titleLanguage: TitleLanguage?, rank: Int?) {
    // Beside large text, the score would leave the facts too little room for a word.
    val scoreBelow = LocalDensity.current.fontScale >= LARGE_TEXT
    Row(
        modifier = Modifier.fillMaxWidth().padding(ItemGap),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        rank?.let { Rank(it) }
        MediaCover(media, StandardCover)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)) {
            Text(
                text = media.title.shownIn(titleLanguage),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            Facts(listOfNotNull(media.formatName(), media.startYear?.toString(), media.lengthInWords()))
            Facts(media.genres.take(SHOWN_GENRES))
            if (scoreBelow) AverageScore(media)
        }
        if (!scoreBelow) AverageScore(media)
    }
}

@Composable
private fun CompactContent(media: MediaCard, titleLanguage: TitleLanguage?, rank: Int?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        rank?.let { Rank(it) }
        MediaCover(media, CompactCover)
        Column(Modifier.weight(1f)) {
            Text(
                text = media.title.shownIn(titleLanguage),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ItemGap),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Facts(listOfNotNull(media.formatName(), media.startYear?.toString()))
                AverageScore(media)
            }
        }
    }
}

/** Wide enough for most ranks, so that the covers of a list stand below each other. */
@Composable
private fun Rank(rank: Int) {
    Text(
        text = stringResource(Res.string.rank, rank),
        modifier = Modifier.widthIn(min = 40.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        style = MaterialTheme.typography.titleMedium,
    )
}

/** The [facts] on a line, or nothing at all when there are none. */
@Composable
private fun Facts(facts: List<String>) {
    if (facts.isEmpty()) return
    Text(
        // The space before a dot doesn't break, so that no line starts with one.
        text = facts.joinToString("\u00A0· "),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** The average of AniList's users, when there is one. */
@Composable
private fun AverageScore(media: MediaCard) {
    val score = media.weightedScore ?: return
    val value = stringResource(Res.string.score_percent, score)
    IconValue(AppIcons.AverageScore, value, hint = stringResource(Res.string.average_score, value))
}

@Composable
private fun MediaCard.formatName(): String? = format?.let { stringResource(it.label) }

/** Such as "25 episodes" or "120 chapters". */
@Composable
private fun MediaCard.lengthInWords(): String? = progressTotal?.let { total ->
    val words = if (type == MediaType.ANIME) Res.plurals.episode_count else Res.plurals.chapter_count
    pluralStringResource(words, total, total)
}

/** What a [CatalogueCard] leaves room for while its list is loading. */
@Composable
fun CatalogueCardPlaceholder(layout: ListLayout, modifier: Modifier = Modifier) {
    when (layout) {
        ListLayout.Standard -> Card(modifier) {
            PlaceholderRow(StandardCover, Modifier.padding(ItemGap)) {
                Placeholder(Modifier.fillMaxWidth(fraction = 0.8f).height(14.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.5f).height(10.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.6f).height(10.dp))
            }
        }

        ListLayout.Compact -> PlaceholderRow(CompactCover, modifier) {
            Placeholder(Modifier.fillMaxWidth(fraction = 0.7f).height(12.dp))
            Placeholder(Modifier.fillMaxWidth(fraction = 0.4f).height(10.dp))
        }
    }
}

@Composable
private fun PlaceholderRow(cover: Modifier, modifier: Modifier = Modifier, lines: @Composable () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Placeholder(cover, RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
        Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) { lines() }
    }
}

private val StandardCover = Modifier.size(width = 72.dp, height = 104.dp)
private val CompactCover = Modifier.size(width = 40.dp, height = 56.dp)

private const val SHOWN_GENRES = 3
private const val LARGE_TEXT = 1.5f

/** The first two are ranked, one has no score, one has nothing but a title, and the last is still loading. */
@FormFactorPreviews
@Composable
internal fun StandardCatalogueCardPreview() {
    CatalogueCardPreview(ListLayout.Standard)
}

@FormFactorPreviews
@Composable
internal fun CompactCatalogueCardPreview() {
    CatalogueCardPreview(ListLayout.Compact)
}

@Composable
private fun CatalogueCardPreview(layout: ListLayout) {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid {
                itemsIndexed(PreviewCatalogue) { index, media ->
                    CatalogueCard(media, titleLanguage = null, layout, rank = (index + 1).takeIf { it <= 2 })
                }
                item { CatalogueCardPlaceholder(layout) }
            }
        }
    }
}
