// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/** A button's [label] and what it does. */
@Immutable
data class LabeledAction(val label: String, val onClick: () -> Unit)

/**
 * Says why there is no content, centred where the content would be: an empty state, in its Feature's own icon and
 * words, or a failed load, which `core:ui`'s `LoadFailureMessage` words.
 *
 * It fills the space it is given, and is as tall as its words in a list or a sheet, which has no [icon].
 */
@Composable
fun StateMessage(
    icon: AppIcons?,
    title: String,
    modifier: Modifier = Modifier,
    line: String? = null,
    action: LabeledAction? = null,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(AniKansoTheme.spacing.large),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val colors = MaterialTheme.colorScheme
        if (icon != null) {
            Icon(
                icon.painter(),
                contentDescription = null,
                Modifier.size(StateIconSize),
                tint = colors.onSurfaceVariant,
            )
        }
        Text(
            text = title,
            modifier = Modifier.padding(top = if (icon == null) 0.dp else StateTitleGap),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        if (line != null) {
            Text(
                text = line,
                modifier = Modifier.padding(top = AniKansoTheme.spacing.extraSmall),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (action != null) {
            Button(
                onClick = action.onClick,
                modifier = Modifier.padding(top = AniKansoTheme.spacing.medium).pointerHoverIcon(PointerIcon.Hand),
            ) {
                Text(action.label)
            }
        }
    }
}

/**
 * A screen's whole content while it has none: its [StateMessage], which scrolls as the content does, so that pulling it
 * down in a [RefreshBox] refreshes too. [contentPadding] is what the screen's scaffold gives.
 */
@Composable
fun StatePage(
    icon: AppIcons,
    title: String,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    line: String? = null,
    action: LabeledAction? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val windowHeight = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            StateMessage(
                icon = icon,
                title = title,
                modifier = Modifier.heightIn(min = windowHeight).padding(contentPadding),
                line = line,
                action = action,
            )
        }
    }
}

private val StateIconSize = 40.dp
private val StateTitleGap = 12.dp

@FormFactorPreviews
@Composable
internal fun StateMessagePreview() {
    AniKansoPreview {
        Surface {
            StateMessage(
                icon = AppIcons.Library,
                title = PREVIEW_EMPTY_TITLE,
                action = LabeledAction("Browse Discover", onClick = {}),
            )
        }
    }
}

@FormFactorPreviews
@Composable
internal fun StatePagePreview() {
    AniKansoPreview {
        Surface {
            StatePage(AppIcons.CaughtUp, "You’re all caught up", PaddingValues(), line = "Next: Harbour Lights Ep 6")
        }
    }
}

private const val PREVIEW_EMPTY_TITLE = "No anime in your Library yet"
