// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import dev.vlamikx.anikanso.core.designsystem.component.ExpandButton
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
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
 * The first [TAGS_AT_FIRST] tags, or all, from the best fitting one down. Those that give something away join them in
 * their places, in a colour of their own, once someone wants them, also while the others are folded. Nothing without any
 * tag.
 */
@Composable
internal fun TagsCard(
    tags: List<MediaTag>,
    unfolded: Unfolded,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tags.isEmpty()) return
    val others = tags.filterNot { it.isSpoiler }
    val first = if (unfolded.allTags) others else others.take(TAGS_AT_FIRST)
    val shown = tags.filter { if (it.isSpoiler) unfolded.spoilerTags else it in first }
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.tags),
        action = { if (others.size < tags.size) SpoilerToggle(unfolded.spoilerTags, onEvent) },
        isExpanded = unfolded.allTags,
    ) {
        if (shown.isEmpty()) return@SectionCard
        Column {
            ChipLines { TagChips(shown, onEvent) }
            if (others.size > TAGS_AT_FIRST) {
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

@Composable
private fun SpoilerToggle(isShown: Boolean, onEvent: (MediaEvent) -> Unit) {
    TextButton(
        onClick = { onEvent(MediaEvent.SpoilerTagsToggled) },
        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
    ) {
        Text(stringResource(if (isShown) Res.string.hide_spoilers else Res.string.show_spoilers))
    }
}

@Composable
private fun TagChips(tags: List<MediaTag>, onEvent: (MediaEvent) -> Unit) = tags.forEach { tag ->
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
    if (description.isNullOrBlank()) chip() else Tooltip(description, content = chip)
}

private const val TAGS_AT_FIRST = 10
