// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.motion.rememberCoverDeparture
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.shownIn
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlin.time.Instant

/**
 * A Library entry as a row from edge to edge of a block that holds several, such as the anime on Home: the cover, the
 * title, then the progress, the countdown to the next episode and the marks. It leaves out the format, the score and the
 * progress bar of a [StandardItem]. In the Compact [layout] the cover, the title and the button take less room.
 *
 * [onPlusOne] and [now] work as those of a [StandardItem].
 */
@Composable
fun BlockItem(
    item: LibraryItem,
    now: Instant,
    layout: ListLayout,
    onClick: () -> Unit,
    onPlusOne: () -> Unit,
    modifier: Modifier = Modifier,
    contextMenu: ImmutableList<ContextMenuItem> = persistentListOf(),
    longPress: ContextMenuItem? = null,
) {
    val compact = layout == ListLayout.Compact
    val departure = rememberCoverDeparture(item.media.id)
    ClickableSurface(departure.opening(onClick), modifier, contextMenu = contextMenu, longPress = longPress) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AniKansoTheme.spacing.medium)
                .padding(vertical = if (compact) AniKansoTheme.spacing.extraSmall else AniKansoTheme.spacing.small),
            horizontalArrangement = Arrangement.spacedBy(ItemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediaCover(item.media, Modifier.size(if (compact) CompactCoverSize else BlockCoverSize), departure.flight)
            Facts(item, now, titleLines = if (compact) 1 else 2, Modifier.weight(1f))
            if (item.isInProgress) {
                PlusOne(item) { label, text ->
                    if (compact) {
                        TextButton(onClick = onPlusOne, modifier = label, enabled = item.canAdvance) { text() }
                    } else {
                        FilledTonalButton(
                            onClick = onPlusOne,
                            modifier = label,
                            enabled = item.canAdvance,
                            contentPadding = PaddingValues(horizontal = AniKansoTheme.spacing.medium),
                        ) { text() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Facts(item: LibraryItem, now: Instant, titleLines: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = item.media.title.shownIn(item.titleLanguage),
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall,
        )
        // What has no room goes to the next line whole, so a countdown is never broken in two.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ItemGap),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Progress(item, counting = true)
            Countdown(item, now)
            Marks(item)
        }
    }
}

private val BlockCoverSize = DpSize(width = 48.dp, height = 68.dp)

@FormFactorPreviews
@Composable
internal fun BlockItemPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid {
                for (layout in ListLayout.entries) {
                    items(PreviewItems) { BlockItem(it, PreviewNow, layout, onClick = {}, onPlusOne = {}) }
                }
            }
        }
    }
}
