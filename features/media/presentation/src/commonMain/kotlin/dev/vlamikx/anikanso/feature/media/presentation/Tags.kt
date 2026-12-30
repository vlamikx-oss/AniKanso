// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import dev.vlamikx.anikanso.core.designsystem.component.ExpandButton
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.TonalChip
import dev.vlamikx.anikanso.feature.media.domain.MediaTag
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.hide_spoilers
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_all_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_fewer_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_spoilers
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.tag_with_rank
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.tags
import org.jetbrains.compose.resources.stringResource

/**
 * The first [TAGS_AT_FIRST] tags, or all, from the best fitting one down. Those that give something away keep their
 * places among them, but only show once someone wants them, in a colour of their own. Nothing without any tag.
 */
@Composable
internal fun TagsCard(
    tags: List<MediaTag>,
    unfolded: Unfolded,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tags.isEmpty()) return
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.tags),
        action = {
            if (tags.any { it.isSpoiler }) {
                SpoilerToggle(unfolded.spoilerTags, onToggle = { onEvent(MediaEvent.SpoilerTagsToggled) })
            }
        },
        isExpanded = unfolded.allTags,
    ) {
        Column {
            // Each chip has its own gap, which a hidden one takes with it.
            FlowRow {
                (if (unfolded.allTags) tags else tags.take(TAGS_AT_FIRST)).forEach { tag ->
                    Appearing(visible = !tag.isSpoiler || unfolded.spoilerTags) {
                        TagChip(tag, onEvent, Modifier.padding(end = AniKansoTheme.spacing.small))
                    }
                }
            }
            if (tags.size > TAGS_AT_FIRST) {
                ExpandButton(
                    label = stringResource(
                        if (unfolded.allTags) Res.string.show_fewer_tags else Res.string.show_all_tags,
                    ),
                    isExpanded = unfolded.allTags,
                    onToggle = { onEvent(MediaEvent.AllTagsToggled) },
                    showsLabel = false,
                )
            }
        }
    }
}

/** Beside the title of a card, of which it shows or hides what gives something away. */
@Composable
internal fun SpoilerToggle(isShown: Boolean, onToggle: () -> Unit) {
    TextButton(onToggle, Modifier.pointerHoverIcon(PointerIcon.Hand)) {
        Text(stringResource(if (isShown) Res.string.hide_spoilers else Res.string.show_spoilers))
    }
}

@Composable
private fun TagChip(tag: MediaTag, onEvent: (MediaEvent) -> Unit, modifier: Modifier = Modifier) {
    val rank = tag.rank
    val label = if (rank == null) tag.name else stringResource(Res.string.tag_with_rank, tag.name, rank)
    val chip = @Composable {
        TonalChip(
            label = label,
            onClick = { onEvent(MediaEvent.TagClicked(tag.name)) },
            isSpoiler = tag.isSpoiler,
        )
    }
    val description = tag.description
    if (description.isNullOrBlank()) Box(modifier) { chip() } else Tooltip(description, modifier, chip)
}

private const val TAGS_AT_FIRST = 10
