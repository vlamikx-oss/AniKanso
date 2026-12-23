// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.type_anime
import dev.vlamikx.anikanso.core.resources.generated.resources.type_manga
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Switches a screen between its anime and its manga. Neither is on while [selected] is null. */
@Composable
fun TypeSwitch(selected: MediaType?, onPick: (MediaType) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier) {
        MediaType.entries.forEachIndexed { index, type ->
            SegmentedButton(
                selected = type == selected,
                onClick = { onPick(type) },
                shape = SegmentedButtonDefaults.itemShape(index, MediaType.entries.size),
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                // The button draws its icon at the top of a large font, so the check is part of the label.
                icon = {},
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (type == selected) {
                        Icon(AppIcons.Done.painter(), null, Modifier.size(SegmentedButtonDefaults.IconSize))
                    }
                    Text(stringResource(type.word), maxLines = 1)
                }
            }
        }
    }
}

private val MediaType.word: StringResource
    get() = when (this) {
        MediaType.ANIME -> Res.string.type_anime
        MediaType.MANGA -> Res.string.type_manga
    }
