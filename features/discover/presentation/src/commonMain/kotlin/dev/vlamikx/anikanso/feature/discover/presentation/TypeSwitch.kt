// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.type_anime
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.type_manga
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The landing's switch between anime and manga. */
@Composable
internal fun TypeSwitch(shown: MediaType, onPick: (MediaType) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.padding(horizontal = AniKansoTheme.spacing.medium)) {
        MediaType.entries.forEachIndexed { index, type ->
            SegmentedButton(
                selected = type == shown,
                onClick = { onPick(type) },
                shape = SegmentedButtonDefaults.itemShape(index, MediaType.entries.size),
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            ) { Text(stringResource(type.switchLabel)) }
        }
    }
}

private val MediaType.switchLabel: StringResource
    get() = when (this) {
        MediaType.ANIME -> Res.string.type_anime
        MediaType.MANGA -> Res.string.type_manga
    }
