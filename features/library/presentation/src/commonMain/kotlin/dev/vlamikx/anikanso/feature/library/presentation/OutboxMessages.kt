// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.model.viewerIdOrNull
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageSource
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.MessagesPreview
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.api.SetAside
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.add_back
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.already_there
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.deletion_lost
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.edit_rejected
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.newer_kept
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.newer_kept_entries
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.remove_anyway
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.removed_elsewhere
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.use_mine
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Tells the Viewer what became of the edits that didn't go through as they were made (ADR-0066). */
@ContributesIntoSet(AppScope::class)
@Inject
internal class OutboxMessages(
    private val outbox: LibraryOutbox,
    private val repository: LibraryRepository,
    private val messages: AppMessages,
    private val session: Session,
) : MessageSource {

    override suspend fun postMessages() = coroutineScope {
        outbox.events.collect { event ->
            val message = event.toMessage(repository.titleLanguage.first()) { launch { bringBack(it) } }
            // "Sync and log out" ends the Session right after its flush. A Guest has nothing to bring back.
            if (session.state.value.viewerIdOrNull != null) messages.post(message)
        }
    }

    /** A failure must not end the messages after it. */
    private suspend fun bringBack(what: SetAside) {
        runSuspendCatching { outbox.bringBack(what) }.onFailure { log.e(it) { "Bringing an edit back failed" } }
    }
}

private val log = Logger.withTag("OutboxMessages")

private fun OutboxEvent.toMessage(language: TitleLanguage, bringBack: (SetAside) -> Unit): AppMessage {
    fun about(title: MediaTitle) = listOf(title.shownIn(language))
    return when (this) {
        is OutboxEvent.NewerKept -> AppMessage(
            text = titles.singleOrNull()?.let { MessageText.Plain(Res.string.newer_kept, about(it)) }
                ?: MessageText.Counted(Res.plurals.newer_kept_entries, titles.size),
            action = MessageAction(Res.string.use_mine) { bringBack(mine) },
        )

        is OutboxEvent.AlreadyThere -> AppMessage(
            text = MessageText.Plain(Res.string.already_there, about(title)),
            action = mine?.let { MessageAction(Res.string.use_mine) { bringBack(it) } },
        )

        is OutboxEvent.RemovedElsewhere -> AppMessage(
            text = MessageText.Plain(Res.string.removed_elsewhere, about(title)),
            action = MessageAction(Res.string.add_back) { bringBack(entry) },
        )

        is OutboxEvent.DeletionLost -> AppMessage(
            text = MessageText.Plain(Res.string.deletion_lost, about(title)),
            action = MessageAction(Res.string.remove_anyway) { bringBack(deletion) },
        )

        is OutboxEvent.Rejected -> AppMessage(MessageText.Plain(Res.string.edit_rejected, about(title)))
    }
}

@FormFactorPreviews
@Composable
internal fun ConflictMessagesPreview() = EventsPreview(
    OutboxEvent.NewerKept(listOf(PreviewTitle), NothingAside),
    OutboxEvent.NewerKept(listOf(PreviewTitle, PreviewTitle, PreviewTitle), NothingAside),
)

@FormFactorPreviews
@Composable
internal fun EntryMessagesPreview() = EventsPreview(
    OutboxEvent.AlreadyThere(mediaId = 1, PreviewTitle, NothingAside),
    OutboxEvent.RemovedElsewhere(mediaId = 1, PreviewTitle, NothingAside),
    OutboxEvent.DeletionLost(mediaId = 1, PreviewTitle, NothingAside),
    OutboxEvent.Rejected(mediaId = 1, PreviewTitle),
)

@Composable
private fun EventsPreview(vararg events: OutboxEvent) =
    MessagesPreview(events.map { it.toMessage(TitleLanguage.ROMAJI, bringBack = {}) })

private val PreviewTitle = MediaTitle(romaji = "The Lantern Keeper’s Apprentice", english = null, native = null)

private object NothingAside : SetAside
