// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.motion.unfolding
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.caught_up
import dev.vlamikx.anikanso.core.resources.generated.resources.edit_entry
import org.jetbrains.compose.resources.stringResource

/**
 * A Library entry on the page of its title, which has the cover and the title already: the status in words, the Viewer's
 * score, the progress with its bar, and a +1. A click anywhere else, [onEdit], is for the sheet that edits the entry.
 *
 * [onPlusOne] counts one more episode or chapter. Unlike in a list, every status but Completed has it: whoever opens the
 * page of a title they planned or paused may be starting it. It is disabled once nothing more is out.
 */
@Composable
fun EntryItem(item: LibraryItem, onEdit: () -> Unit, onPlusOne: () -> Unit, modifier: Modifier = Modifier) {
    val editLabel = stringResource(Res.string.edit_entry)
    ClickableSurface(
        onClick = onEdit,
        // What a screen reader says a click does. The click itself is the surface's.
        modifier = modifier.semantics { onClick(label = editLabel, action = null) }.pointerHoverIcon(PointerIcon.Hand),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) {
            // With large text, the score goes under the status.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                StatusButton(item)
                ScoreDisplay(item.scoreRaw, item.scoreFormat)
            }
            ProgressRow(item, onPlusOne)
        }
    }
}

/** It looks like the button that it is for, and leaves the click to the card, which does the same. */
@Composable
private fun StatusButton(item: LibraryItem) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.unfolding(MaterialTheme.motionScheme),
        shape = CircleShape,
        color = colors.secondaryContainer,
    ) {
        Swapping(item.status, contentKey = { it.name }) { status ->
            Row(
                modifier = Modifier
                    .heightIn(min = StatusHeight)
                    .padding(start = AniKansoTheme.spacing.small, end = AniKansoTheme.spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(status.icon.painter(filled = true), contentDescription = null)
                Text(stringResource(status.label(item.media.type)), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ProgressRow(item: LibraryItem, onPlusOne: () -> Unit) {
    Row(
        // As tall without the button, so that nothing below it moves when it goes.
        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Progress(item, counting = true)
        // Why the button is disabled.
        if (item.isCaughtUp) {
            HintedIcon(AppIcons.CaughtUp, stringResource(Res.string.caught_up), MaterialTheme.colorScheme.tertiary)
        }
        val fraction = item.fractionDone
        if (fraction != null) ProgressBar(fraction, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
        Appearing(item.status != MediaListStatus.COMPLETED) {
            PlusOne(item) { label, text ->
                FilledTonalButton(
                    onClick = onPlusOne,
                    modifier = label.pointerHoverIcon(PointerIcon.Hand),
                    enabled = !item.isAtLimit,
                    contentPadding = PaddingValues(horizontal = AniKansoTheme.spacing.medium),
                ) { text() }
            }
        }
    }
}

private val StatusHeight = 40.dp

/** What a small button takes with the room for a finger around it. */
private val ButtonHeight = 48.dp

@FormFactorPreviews
@Composable
internal fun EntryItemPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid {
                items(PreviewItems) { ItemCard { EntryItem(it, onEdit = {}, onPlusOne = {}) } }
            }
        }
    }
}
