// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.motion.rememberCoverDeparture
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.shownIn
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/**
 * A Library entry as a card, for the Standard list layout: the cover, the title, the format with the countdown to the
 * next episode and the marks, a progress bar, the progress and the Viewer's score. [CompactItem] is the other layout.
 *
 * [onPlusOne] counts one more episode or chapter. Its button shows on an entry being watched or read, disabled once
 * nothing more is out. Without [onPlusOne] there is no button. [now] is what the countdown counts from.
 */
@Composable
fun StandardItem(
    item: LibraryItem,
    now: Instant,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPlusOne: (() -> Unit)? = null,
    contextMenu: ImmutableList<ContextMenuItem> = persistentListOf(),
    longPress: ContextMenuItem? = null,
) {
    val departure = rememberCoverDeparture(item.media.id)
    ItemCard(modifier) {
        ClickableSurface(departure.opening(onClick), contextMenu = contextMenu, longPress = longPress) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(ItemGap),
                horizontalArrangement = Arrangement.spacedBy(ItemGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaCover(item.media, Modifier.size(StandardCoverSize), departure.flight)
                Facts(item, now, Modifier.weight(1f))
                if (onPlusOne != null && item.isInProgress) {
                    PlusOne(item) { label, text ->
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
private fun Facts(item: LibraryItem, now: Instant, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)) {
        Text(
            text = item.media.title.shownIn(item.titleLanguage),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ItemGap),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            item.media.format?.let { format ->
                Text(
                    text = stringResource(format.label),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Countdown(item, now)
            Marks(item)
        }
        item.fractionDone?.let { ProgressBar(it) }
        // On a narrow card with large text, the score goes under the progress.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Progress(item)
            ScoreDisplay(item.scoreRaw, item.scoreFormat)
        }
    }
}

/** The progress as a bar. The progress in numbers says it to a screen reader, so the bar stays silent. */
@Composable
internal fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(fraction, MaterialTheme.motionScheme.defaultSpatialSpec())
    LinearProgressIndicator(
        progress = { shown },
        modifier = modifier
            .padding(vertical = AniKansoTheme.spacing.extraSmall)
            .fillMaxWidth()
            .height(6.dp)
            .clearAndSetSemantics {},
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@FormFactorPreviews
@Composable
internal fun StandardItemPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid {
                items(PreviewItems) { StandardItem(it, PreviewNow, onClick = {}, onPlusOne = {}) }
            }
        }
    }
}
