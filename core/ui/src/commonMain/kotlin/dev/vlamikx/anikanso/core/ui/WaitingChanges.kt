// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.log_in
import dev.vlamikx.anikanso.core.resources.generated.resources.sync_now
import dev.vlamikx.anikanso.core.resources.generated.resources.waiting_to_sync
import dev.vlamikx.anikanso.core.resources.generated.resources.waiting_to_sync_line
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Says in a top bar that [count] changes wait until AniList has them. A click explains it and offers to sync now, or to
 * log in again while the Session is [lapsed]. With nothing waiting it isn't there.
 */
@Composable
fun WaitingChanges(
    count: Int,
    lapsed: Boolean,
    onSyncNow: () -> Unit,
    onLogIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count == 0) return
    var explained by remember { mutableStateOf(false) }
    Box(modifier) {
        ControlHint(pluralStringResource(Res.plurals.waiting_to_sync, count, count)) { label ->
            TextButton(onClick = { explained = true }, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
                Icon(
                    AppIcons.WaitingToSync.painter(),
                    contentDescription = null,
                    modifier = Modifier.padding(end = AniKansoTheme.spacing.extraSmall).size(IconSize),
                )
                Text("$count", Modifier.clearAndSetSemantics {})
            }
        }
        DropdownMenu(expanded = explained, onDismissRequest = { explained = false }) {
            WaitingChangesExplanation(
                count = count,
                lapsed = lapsed,
                onAction = {
                    explained = false
                    if (lapsed) onLogIn() else onSyncNow()
                },
            )
        }
    }
}

@Composable
private fun WaitingChangesExplanation(count: Int, lapsed: Boolean, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = ExplanationWidth)
            .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small),
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        Text(
            text = pluralStringResource(Res.plurals.waiting_to_sync, count, count),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(Res.string.waiting_to_sync_line),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        FilledTonalButton(onClick = onAction, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
            Text(stringResource(if (lapsed) Res.string.log_in else Res.string.sync_now))
        }
    }
}

private val IconSize = 24.dp
private val ExplanationWidth = 320.dp

/** The indicator, and under it what a click on it shows, for a Viewer and for one whose Session lapsed. */
@FormFactorPreviews
@Composable
internal fun WaitingChangesPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            ) {
                WaitingChanges(count = 2, lapsed = false, onSyncNow = {}, onLogIn = {})
                for ((count, lapsed) in listOf(2 to false, 1 to true)) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                        WaitingChangesExplanation(count, lapsed, onAction = {})
                    }
                }
            }
        }
    }
}
