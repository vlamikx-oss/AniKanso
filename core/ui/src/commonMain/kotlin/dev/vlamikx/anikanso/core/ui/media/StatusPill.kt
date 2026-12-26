// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import org.jetbrains.compose.resources.stringResource

/**
 * The [status] of a title in the Viewer's Library, as a word on a pill of this [color]. It is for the lists of the
 * Catalogue: a word needs no hint, so a long press on it opens the menu of the title. Where the word doesn't fit, it
 * gets smaller.
 */
@Composable
internal fun StatusPill(
    status: MediaListStatus,
    type: MediaType,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondaryContainer,
) {
    Surface(modifier = modifier, shape = CircleShape, color = color) {
        val style = MaterialTheme.typography.labelMedium
        Text(
            text = stringResource(status.label(type)),
            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.small, vertical = 2.dp),
            autoSize = TextAutoSize.StepBased(minFontSize = SmallestText, maxFontSize = style.fontSize),
            maxLines = 1,
            style = style,
        )
    }
}

private val SmallestText = 6.sp
