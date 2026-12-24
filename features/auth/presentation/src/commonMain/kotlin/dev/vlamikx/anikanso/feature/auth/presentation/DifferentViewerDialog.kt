// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.auth.domain.UnsentChanges
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.cancel
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.different_viewer_line
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.different_viewer_log_in
import dev.vlamikx.anikanso.feature.auth.presentation.generated.resources.different_viewer_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Asks before a login that deletes the [changes] of someone else. */
@Composable
internal fun DifferentViewerDialog(changes: UnsentChanges, onLogIn: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel) { DifferentViewerQuestion(changes, onLogIn, onCancel) }
}

@Composable
private fun DifferentViewerQuestion(changes: UnsentChanges, onLogIn: () -> Unit, onCancel: () -> Unit) {
    QuestionCard(
        title = stringResource(Res.string.different_viewer_title, changes.newName),
        buttons = {
            // The second button moves below the first where the two don't fit, as with a long name.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small, Alignment.End)) {
                QuestionButton(stringResource(Res.string.cancel), onCancel)
                QuestionButton(stringResource(Res.string.different_viewer_log_in, changes.newName), onLogIn)
            }
        },
    ) {
        Text(
            pluralStringResource(
                Res.plurals.different_viewer_line,
                changes.count,
                changes.storedName,
                changes.count,
                changes.newName,
            ),
        )
    }
}

@FormFactorPreviews
@Composable
internal fun DifferentViewerPreview() = QuestionPreview {
    DifferentViewerQuestion(UnsentChanges("kanso_reader", count = 3, "yuki_watches"), onLogIn = {}, onCancel = {})
}

/** Shows a [question] as a dialog does, which has a window of its own that no preview has. */
@Composable
internal fun QuestionPreview(question: @Composable () -> Unit) {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
                    .padding(AniKansoTheme.spacing.large),
                contentAlignment = Alignment.Center,
            ) { question() }
        }
    }
}

private const val SCRIM_ALPHA = 0.32f
