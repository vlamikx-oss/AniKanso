// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.media.addedMessage
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.vlamikx.anikanso.feature.media.domain.MediaTracking
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Viewer's Library for the page of a title. It lives as long as the app, so that a title can still be taken out again
 * after its page has closed.
 */
@SingleIn(AppScope::class)
@Inject
internal class MediaLibrary(
    private val session: Session,
    private val repository: MediaRepository,
    private val actions: LibraryEntryActions,
    private val outbox: LibraryOutbox,
    private val messages: AppMessages,
    dispatchers: DispatcherProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** What it has of the media [mediaId], or null for a Guest. A lapsed Session still has its Library. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    fun tracking(mediaId: Int): Flow<MediaTracking?> = session.state
        .map { it == SessionState.Guest }
        .distinctUntilChanged()
        .flatMapLatest { isGuest -> if (isGuest) flowOf(null) else repository.tracking(mediaId) }

    /**
     * Logs one more episode or chapter of the media [mediaId], and says what came of it. Whoever asks and is gone before it
     * is stored, as with the page that closes, doesn't stop it.
     */
    suspend fun plusOne(mediaId: Int): IncrementResult =
        withContext(NonCancellable) { actions.incrementProgress(mediaId) }

    /**
     * Adds [media] with this [status], says so with its [title], and offers to undo it. The offer ends once AniList turns
     * out to have had an entry of it: that one stays, and the Outbox says so.
     */
    fun add(media: MediaCard, title: String, status: MediaListStatus) = launchLogged("Adding a title failed") {
        // It may have been added elsewhere by now, or by a second tap. Then there is nothing to say, or to undo.
        if (!actions.add(media.id, status)) return@launchLogged
        val offer = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            outbox.events.first { it is OutboxEvent.AlreadyThere && it.mediaId == media.id }
        }
        messages.post(
            addedMessage(title, status.label(media.type), offer) {
                launchLogged("Undoing an addition failed") { actions.undoAdd(media.id) }
            },
        )
    }

    private fun launchLogged(failure: String, block: suspend () -> Unit) {
        scope.launch { runSuspendCatching { block() }.onFailure { log.e(it) { failure } } }
    }
}

private val log = Logger.withTag("MediaLibrary")
