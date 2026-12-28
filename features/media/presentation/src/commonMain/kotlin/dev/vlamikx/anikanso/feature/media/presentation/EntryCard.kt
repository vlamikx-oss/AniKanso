// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.motion.unfolding
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.StatusOrder
import dev.vlamikx.anikanso.core.resources.generated.resources.add_to_planning
import dev.vlamikx.anikanso.core.ui.media.EntryItem
import dev.vlamikx.anikanso.core.ui.media.icon
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.add_with_other_status
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.log_in_to_track
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** What the Viewer's Library has of [media], or how to add it. A Guest can log in. */
@Composable
internal fun EntryCard(
    media: MediaCard,
    entry: EntryContent,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier.testTag(TestTags.ENTRY).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Swapping(entry, Modifier.unfolding(MaterialTheme.motionScheme)) { shown ->
            when (shown) {
                EntryContent.Guest -> LogInToTrack(onClick = { onEvent(MediaEvent.LogInClicked) })

                EntryContent.NotInLibrary ->
                    AddToLibrary(media.type, onAdd = { onEvent(MediaEvent.AddClicked(it)) })

                is EntryContent.InLibrary -> EntryItem(
                    item = shown.item,
                    onEdit = { onEvent(MediaEvent.EditEntryClicked(media.id)) },
                    onPlusOne = {
                        // As on Home.
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        onEvent(MediaEvent.PlusOneClicked)
                    },
                )
            }
        }
    }
}

/** In a wide window, no wider than the trailer below. The card's own width is passed down as the least, so drop that. */
@Composable
@ReadOnlyComposable
private fun Modifier.buttonRow(): Modifier = this
    .padding(AniKansoTheme.spacing.medium)
    .wrapContentWidth(Alignment.Start)
    .widthIn(max = MaxActionWidth)
    .fillMaxWidth()

@Composable
private fun LogInToTrack(onClick: () -> Unit) {
    MainButton(
        icon = AppIcons.Profile,
        label = stringResource(Res.string.log_in_to_track),
        onClick = onClick,
        modifier = Modifier.buttonRow(),
    )
}

/** Planning in one click, and every other status in a menu. */
@Composable
private fun AddToLibrary(type: MediaType, onAdd: (MediaListStatus) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.buttonRow(),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainButton(
            icon = AppIcons.Increase,
            label = stringResource(SharedRes.string.add_to_planning),
            onClick = { onAdd(MediaListStatus.PLANNING) },
            modifier = Modifier.weight(1f),
        )
        Box {
            ControlHint(stringResource(Res.string.add_with_other_status)) { label ->
                OutlinedIconButton(
                    onClick = { open = true },
                    modifier = label.pointerHoverIcon(PointerIcon.Hand),
                ) { Icon(AppIcons.Expand.painter(), contentDescription = null) }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                OtherStatuses(
                    type = type,
                    onPick = { status ->
                        open = false
                        onAdd(status)
                    },
                )
            }
        }
    }
}

/** What is in the menu: every status but Planning, which has the button. */
@Composable
internal fun OtherStatuses(type: MediaType, onPick: (MediaListStatus) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        for (status in StatusOrder - MediaListStatus.PLANNING) {
            DropdownMenuItem(
                text = { Text(stringResource(status.label(type))) },
                onClick = { onPick(status) },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                leadingIcon = { Icon(status.icon.painter(), contentDescription = null) },
            )
        }
    }
}

@Composable
private fun MainButton(icon: AppIcons, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick, modifier.pointerHoverIcon(PointerIcon.Hand)) {
        Icon(icon.painter(), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(label, textAlign = TextAlign.Center)
    }
}
