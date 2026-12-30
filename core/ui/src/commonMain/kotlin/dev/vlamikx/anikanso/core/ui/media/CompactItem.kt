// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.motion.rememberCoverDeparture
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.shownIn
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * A Library entry as a line, for the Compact list layout: a small cover, the title, then the progress, the Viewer's
 * score and the marks. It leaves out the format, the countdown and the progress bar of a [StandardItem], and its
 * [onPlusOne] works the same.
 */
@Composable
fun CompactItem(
    item: LibraryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPlusOne: (() -> Unit)? = null,
    contextMenu: ImmutableList<ContextMenuItem> = persistentListOf(),
    longPress: ContextMenuItem? = null,
) {
    val departure = rememberCoverDeparture(item.media.id)
    ClickableSurface(departure.opening(onClick), modifier, contextMenu = contextMenu, longPress = longPress) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ItemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediaCover(item.media, Modifier.size(CompactCoverSize), departure.flight)
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.media.title.shownIn(item.titleLanguage),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ItemGap),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Progress(item)
                    ScoreDisplay(item.scoreRaw, item.scoreFormat)
                    Marks(item)
                }
            }
            if (onPlusOne != null && item.isInProgress) {
                PlusOne(item) { label, text ->
                    TextButton(onClick = onPlusOne, modifier = label, enabled = item.canAdvance) { text() }
                }
            }
        }
    }
}

@FormFactorPreviews
@Composable
internal fun CompactItemPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid {
                items(PreviewItems) { CompactItem(it, onClick = {}, onPlusOne = {}) }
            }
        }
    }
}
