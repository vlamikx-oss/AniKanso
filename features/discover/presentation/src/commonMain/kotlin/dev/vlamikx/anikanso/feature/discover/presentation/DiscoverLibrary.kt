// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.viewerIdOrNull
import dev.vlamikx.anikanso.core.resources.generated.resources.undo
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.added_to_planning
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The Viewer's Library for every screen of Discover. It lives as long as the app, so that a title can still be taken
 * out again after its screen has closed.
 */
@SingleIn(AppScope::class)
@Inject
internal class DiscoverLibrary(
    private val session: Session,
    repository: DiscoverRepository,
    private val actions: LibraryEntryActions,
    private val outbox: LibraryOutbox,
    private val messages: AppMessages,
    dispatchers: DispatcherProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    /** What the lists show of it, or null for a Guest. A lapsed Session still has its Library. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val shown: Flow<ViewerLibrary?> = session.state
        .map { it.viewerIdOrNull }
        .distinctUntilChanged()
        .flatMapLatest { viewerId ->
            if (viewerId == null) {
                flowOf(null)
            } else {
                repository.libraryStatuses.map { ViewerLibrary(it.byMedia.toImmutableMap(), it.isFetched) }
            }
        }

    /** Whether AniList can filter by it now, which takes a login that it still accepts. */
    val isSearchable: Boolean get() = session.state.value.isLoggedIn

    /** [isSearchable], now and each time it changes. */
    val searchable: Flow<Boolean> = session.state.map { it.isLoggedIn }.distinctUntilChanged()

    /**
     * Adds the media [mediaId] as Planning, says so with its [title], and offers to undo it. The offer ends once AniList
     * turns out to have had an entry of it: that one stays, and an undo would delete it.
     */
    fun addToPlanning(mediaId: Int, title: String) = launchLogged("Adding a title failed") {
        // It may have been added elsewhere since the menu opened. Then there is nothing to say, or to undo.
        if (!actions.add(mediaId, MediaListStatus.PLANNING)) return@launchLogged
        val offer = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            outbox.events.first { it is OutboxEvent.AlreadyThere && it.mediaId == mediaId }
        }
        messages.post(
            AppMessage(
                text = MessageText.Plain(Res.string.added_to_planning, listOf(title)),
                action = MessageAction(SharedRes.string.undo) {
                    offer.cancel()
                    launchLogged("Undoing an addition failed") { actions.remove(mediaId) }
                },
                owner = offer,
                onDismiss = { offer.cancel() },
            ),
        )
    }

    private fun launchLogged(failure: String, block: suspend () -> Unit) {
        scope.launch { runSuspendCatching { block() }.onFailure { log.e(it) { failure } } }
    }
}

private val SessionState.isLoggedIn: Boolean get() = this is SessionState.LoggedIn

private val log = Logger.withTag("DiscoverLibrary")
