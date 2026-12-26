// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.resources.generated.resources.undo
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.removed_title
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** Removes entries and offers to undo that. It lives as long as the app: the sheet closes as soon as it has asked. */
@SingleIn(AppScope::class)
@Inject
internal class EntryRemoval(
    private val actions: LibraryEntryActions,
    private val messages: AppMessages,
    dispatchers: DispatcherProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** The last offer to undo the removal of each media. An older one that goes must not end it. */
    private val offers = MutableStateFlow(emptyMap<Int, Any>())

    private val lastUndone = MutableStateFlow<UndoneRemoval?>(null)

    /** The removal undone last, once the entry is back. */
    val undone: StateFlow<UndoneRemoval?> = lastUndone.asStateFlow()

    /** Removes the entry of the media [mediaId], and says so with its [title]. */
    fun remove(mediaId: Int, title: String) = launchLogged("Removing an entry failed") {
        actions.remove(mediaId, undoable = true)
        val offer = Any()
        offers.update { it + (mediaId to offer) }
        messages.post(
            AppMessage(
                text = MessageText.Plain(Res.string.removed_title, listOf(title)),
                action = MessageAction(SharedRes.string.undo) {
                    launchLogged("Undoing a removal failed") {
                        actions.undoRemove(mediaId)
                        lastUndone.value = UndoneRemoval(mediaId)
                    }
                },
                // When something else settles it, such as a logout that asks about what waits.
                owner = scope.launch { actions.undoable.first { mediaId !in it } },
                onDismiss = { if (offers.value[mediaId] === offer) actions.settleRemove(mediaId) },
            ),
        )
    }

    private fun launchLogged(failure: String, block: suspend () -> Unit) {
        scope.launch { runSuspendCatching { block() }.onFailure { log.e(it) { failure } } }
    }
}

/** The entry of the media [mediaId] is back. Each undo is another one, also of the same entry. */
internal class UndoneRemoval(val mediaId: Int)

private val log = Logger.withTag("EntryRemoval")
