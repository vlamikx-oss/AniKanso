// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.failureOrNull
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

/**
 * Loads the openings and endings of one title for its page, while [isShown]. They come from another server than the rest
 * of the page, which never waits for them. A failure only leaves them out, or as they were, and nothing on the page says
 * so.
 */
internal class ThemeSongsLoader(
    private val scope: CoroutineScope,
    private val isShown: Flow<Boolean>,
    private val logger: Logger,
    private val songs: (refresh: Boolean) -> Flow<Cached<List<ThemeSong>>>,
    private val show: (List<ThemeSong>) -> Unit,
) {
    private var job: Job? = null

    /** Whether a request for them is running. Another one would only ask the same again. */
    private var fetching = false

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    fun load(refresh: Boolean) {
        if (fetching) return
        fetching = refresh
        // Until a request has ended, a page that was covered meanwhile still wants the refresh.
        var force = refresh
        job?.cancel()
        job = scope.launch {
            isShown.filter { it }.flatMapLatest { songs(force) }.collect { loaded ->
                fetching = loaded.isFetching
                if (!fetching) force = false
                loaded.failureOrNull()?.let { logger.w(it) { "Fetching the Theme songs failed." } }
                show((loaded as? Cached.Content)?.value.orEmpty())
            }
        }
    }

    fun stop() {
        job?.cancel()
        fetching = false
    }
}
