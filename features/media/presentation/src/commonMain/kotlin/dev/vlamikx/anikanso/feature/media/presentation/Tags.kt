// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.ExpandButton
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.feature.media.domain.MediaTag
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.hide_spoiler_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_all_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_fewer_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_spoiler_tags
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.tag_with_rank
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.tags
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The first [TAGS_AT_FIRST] tags, or all. Those that give something away come before them, below the button that shows them
 * and in a colour of their own. Nothing without any tag.
 */
@Composable
internal fun TagsCard(
    tags: List<MediaTag>,
    unfolded: Unfolded,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tags.isEmpty()) return
    val (spoilers, others) = tags.partition { it.isSpoiler }
    SectionCard(
        modifier = modifier,
        title = stringResource(Res.string.tags),
        action = { if (spoilers.isNotEmpty()) SpoilerToggle(spoilers.size, unfolded.spoilerTags, onEvent) },
        isExpanded = unfolded.allTags,
    ) {
        if (others.isEmpty() && !unfolded.spoilerTags) return@SectionCard
        Column {
            ChipLines {
                if (unfolded.spoilerTags) TagChips(spoilers, onEvent)
                TagChips(if (unfolded.allTags) others else others.take(TAGS_AT_FIRST), onEvent)
            }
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
private fun SpoilerToggle(count: Int, isShown: Boolean, onEvent: (MediaEvent) -> Unit) = TonalChip(
    label = if (isShown) {
        stringResource(Res.string.hide_spoiler_tags)
    } else {
        pluralStringResource(Res.plurals.show_spoiler_tags, count, count)
    },
    onClick = { onEvent(MediaEvent.SpoilerTagsToggled) },
    tone = ChipTone.Toggle,
)

@Composable
private fun TagChips(tags: List<MediaTag>, onEvent: (MediaEvent) -> Unit) = tags.forEach { tag ->
    val rank = tag.rank
    val label = if (rank == null) tag.name else stringResource(Res.string.tag_with_rank, tag.name, rank)
    val chip = @Composable {
        TonalChip(
            label = label,
            onClick = { onEvent(MediaEvent.TagClicked(tag.name)) },
            tone = if (tag.isSpoiler) ChipTone.Spoiler else ChipTone.Plain,
        )
    }
    val description = tag.description
    if (description.isNullOrBlank()) chip() else Tooltip(description, content = chip)
}

private const val TAGS_AT_FIRST = 10
