// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.zIndex
import dev.vlamikx.anikanso.core.designsystem.component.BannerButton
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.copy_link
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.more_options
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.open_on_anilist
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.share
import org.jetbrains.compose.resources.stringResource

/**
 * The way back and the overflow, over [content] that begins with a banner. They come first for the keyboard and for a
 * screen reader, as those of a top bar do, although they lie on top.
 */
@Composable
internal fun BannerBar(
    onEvent: (MediaEvent) -> Unit,
    canShare: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        CenteredPane(
            Modifier.zIndex(1f).semantics {
                isTraversalGroup = true
                traversalIndex = -1f
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(AniKansoTheme.spacing.small),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BannerButton { BackButton(onClick = { onEvent(MediaEvent.BackClicked) }) }
                BannerButton { Overflow(onEvent, canShare) }
            }
        }
        content()
    }
}

@Composable
private fun Overflow(onEvent: (MediaEvent) -> Unit, canShare: Boolean) {
    var open by remember { mutableStateOf(false) }

    @Composable
    fun Choice(icon: AppIcons, label: String, event: MediaEvent) {
        DropdownMenuItem(
            text = { Text(label) },
            onClick = {
                open = false
                onEvent(event)
            },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            leadingIcon = { Icon(icon.painter(), contentDescription = null) },
        )
    }

    Box {
        ControlHint(stringResource(Res.string.more_options)) { label ->
            IconButton(onClick = { open = true }, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
                Icon(AppIcons.More.painter(), contentDescription = null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Choice(AppIcons.OpenInBrowser, stringResource(Res.string.open_on_anilist), MediaEvent.OpenOnAniListClicked)
            if (canShare) {
                Choice(AppIcons.Share, stringResource(Res.string.share), MediaEvent.ShareClicked)
            } else {
                Choice(AppIcons.Copy, stringResource(Res.string.copy_link), MediaEvent.ShareClicked)
            }
        }
    }
}
