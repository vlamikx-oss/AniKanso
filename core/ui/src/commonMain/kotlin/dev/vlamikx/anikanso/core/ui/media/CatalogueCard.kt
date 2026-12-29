// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.component.IconValue
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.CoverFlight
import dev.vlamikx.anikanso.core.designsystem.motion.rememberCoverDeparture
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.average_score
import dev.vlamikx.anikanso.core.resources.generated.resources.rank
import dev.vlamikx.anikanso.core.resources.generated.resources.score_percent
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * A title of a list that is AniList's rather than the Viewer's, such as a Chart, in the device's list [layout].
 *
 * Standard is a card: the cover, the title in [titleLanguage], or in a Guest's when that is null, its format, year and
 * length, up to three genres, and AniList's average score. Compact is a line, without the length and the genres. What
 * AniList doesn't know is left out. [rank] is the title's place in a list that is a ranking, and shows as "#1".
 *
 * [status] is the one in the Viewer's Library, and shows as a word on a pill. [contextMenu] is what the item offers
 * besides, and [longPress] the one of them that a long press does at once.
 *
 * Without [onClick] and a menu it does nothing, but the keyboard still reaches it, so that it can walk through the
 * list.
 */
@Composable
fun CatalogueCard(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    layout: ListLayout,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    status: MediaListStatus? = null,
    contextMenu: ImmutableList<ContextMenuItem> = persistentListOf(),
    longPress: ContextMenuItem? = null,
    onClick: (() -> Unit)? = null,
) {
    val departure = rememberCoverDeparture(media.id)
    val open = onClick?.let(departure::opening)
    when (layout) {
        ListLayout.Standard -> ItemCard(modifier) {
            OpenableArea(open, contextMenu = contextMenu, longPress = longPress) {
                StandardContent(media, titleLanguage, rank, status, departure.flight)
            }
        }

        ListLayout.Compact -> OpenableArea(open, modifier, contextMenu, longPress) {
            CompactContent(media, titleLanguage, rank, status, departure.flight)
        }
    }
}

@Composable
private fun StandardContent(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    rank: Int?,
    status: MediaListStatus?,
    flight: CoverFlight,
) {
    // Beside large text, the score would leave the facts too little room for a word.
    val scoreBelow = LocalDensity.current.fontScale >= LARGE_TEXT
    Row(
        modifier = Modifier.fillMaxWidth().padding(ItemGap),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        rank?.let { Rank(it) }
        MediaCover(media, Modifier.size(StandardCoverSize), flight)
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
            status?.let { StatusPill(it, media.type) }
        }
        if (!scoreBelow) AverageScore(media)
    }
}

@Composable
private fun CompactContent(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    rank: Int?,
    status: MediaListStatus?,
    flight: CoverFlight,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        rank?.let { Rank(it) }
        MediaCover(media, Modifier.size(CompactCoverSize), flight)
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
                status?.let { StatusPill(it, media.type) }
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
        text = facts.joinedByDots(),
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

private const val SHOWN_GENRES = 3
private const val LARGE_TEXT = 1.5f

/**
 * The first two are ranked, one has no score, one has nothing but a title, and the last is still loading. All but the
 * first are in the Library.
 */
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
                    CatalogueCard(
                        media = media,
                        titleLanguage = null,
                        layout = layout,
                        rank = (index + 1).takeIf { it <= 2 },
                        status = PreviewItems[index].status.takeIf { index > 0 },
                    )
                }
                item { CatalogueCardPlaceholder(layout) }
            }
        }
    }
}
