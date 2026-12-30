// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.added_title
import dev.vlamikx.anikanso.core.resources.generated.resources.undo
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import kotlinx.coroutines.Job
import org.jetbrains.compose.resources.StringResource

/**
 * Says that [title] was added to the Library with this [status], such as the word "Planning". [onUndo] takes it out again,
 * for as long as the [offer] of that is active. The message ends the offer when it goes.
 */
fun addedMessage(title: String, status: StringResource, offer: Job, onUndo: () -> Unit) = AppMessage(
    text = MessageText.Plain(Res.string.added_title, listOf(title, status)),
    action = MessageAction(Res.string.undo) {
        offer.cancel()
        onUndo()
    },
    owner = offer,
    onDismiss = { offer.cancel() },
)
