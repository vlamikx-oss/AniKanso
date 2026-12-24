// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import org.jetbrains.compose.resources.stringResource

/**
 * How a message looks: Material's snackbar, with [action] as its button when there is one. With a large font the button
 * goes under the text, which would have too little room beside it.
 */
@Composable
fun MessageSnackbar(text: String, action: String?, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val largeFont = LocalDensity.current.fontScale >= LARGE_FONT
    Snackbar(
        modifier = modifier.padding(SnackbarMargin),
        actionOnNewLine = largeFont,
        action = action?.let {
            {
                TextButton(
                    onClick = onAction,
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                    colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
                ) { Text(it) }
            }
        },
        // Its own margins are for one or two lines of small text.
    ) { Text(text, if (largeFont) Modifier.padding(vertical = 8.dp) else Modifier) }
}

private val SnackbarMargin = 12.dp

private const val LARGE_FONT = 1.5f

/** Every one of [messages] under each other, for a preview. In the app they show one at a time. */
@Composable
fun MessagesPreview(messages: List<AppMessage>, modifier: Modifier = Modifier) {
    AniKansoPreview {
        Surface(modifier.fillMaxSize()) {
            Column {
                messages.forEach { message ->
                    MessageSnackbar(
                        message.text.words(),
                        message.action?.let {
                            stringResource(it.label)
                        },
                        onAction = {},
                    )
                }
            }
        }
    }
}

@FormFactorPreviews
@Composable
internal fun FailureMessagesPreview() {
    MessagesPreview(
        LoadFailure.entries.map { syncFailedMessage(it, onRetry = {}) } +
            LoadFailure.entries.map { refreshFailedMessage(it, owner = null, onRetry = {}) },
    )
}
