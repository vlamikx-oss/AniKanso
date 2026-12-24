// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.completed_title
import dev.vlamikx.anikanso.core.resources.generated.resources.rate
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText

/** Says that a +1 completed the entry of [title]. One that isn't [scored] can be now, by [onRate]. */
fun completedMessage(title: String, scored: Boolean, onRate: () -> Unit) = AppMessage(
    text = MessageText.Plain(Res.string.completed_title, listOf(title)),
    action = if (scored) null else MessageAction(Res.string.rate, onRate),
)
