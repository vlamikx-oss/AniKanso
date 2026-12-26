// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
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
                CheckedLabel(stringResource(type.word), checked = type == selected)
            }
        }
    }
}

/**
 * The [word], after a check while it is [checked]. The check gives way where a large font leaves no room for both, and
 * where there is none for the word alone, that shrinks rather than losing its end.
 */
@Composable
private fun CheckedLabel(word: String, checked: Boolean) {
    val gap = AniKansoTheme.spacing.small
    Layout(
        content = {
            Text(word, softWrap = false, maxLines = 1)
            if (checked) Icon(AppIcons.Done.painter(), null, Modifier.size(SegmentedButtonDefaults.IconSize))
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val text = measurables.first().measure(loose.copy(maxWidth = Constraints.Infinity))
        val textWidth = minOf(text.width, constraints.maxWidth)
        val check = measurables.getOrNull(1)?.measure(loose)
        val checkSpace = if (check == null) 0 else check.width + gap.roundToPx()
        val textStart = if (checkSpace + text.width <= constraints.maxWidth) checkSpace else 0
        val height = maxOf(text.height, check?.height ?: 0)
        layout(textStart + textWidth, height) {
            if (textStart > 0) check?.placeRelative(0, (height - check.height) / 2)
            // Around its centre, so that it stays between the paddings.
            val x = textStart + (textWidth - text.width) / 2
            text.placeRelativeWithLayer(x, (height - text.height) / 2) {
                scaleX = textWidth / text.width.toFloat()
                scaleY = scaleX
            }
        }
    }
}

private val MediaType.word: StringResource
    get() = when (this) {
        MediaType.ANIME -> Res.string.type_anime
        MediaType.MANGA -> Res.string.type_manga
    }
