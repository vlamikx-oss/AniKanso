// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.ViewerWriteDao
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.ViewerOptions
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

/** Saves one change at a time on AniList, and then in the `viewer` row. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class ViewerOptionsImpl(
    private val remote: ViewerRemoteDataSource,
    private val database: AppDatabase,
    private val saves: OptionSaves,
) : ViewerOptions {

    /** Two picks of the same option reach AniList in their order, so the last one stays. */
    private val mutex = Mutex()

    // Whoever picked may leave the screen at once. AniList could have the change by then, and the device must follow.
    override suspend fun update(option: ViewerOption): Result<Unit> = withContext(NonCancellable) {
        mutex.withLock {
            val viewerId = remote.update(option).getOrElse { return@withLock Result.failure(it) }
            runSuspendCatching { saves.record { database.viewerWriteDao().store(viewerId, option) } }
                .mapFailure { AppError.Unknown(it) }
        }
    }
}

/**
 * Counts the changes that AniList has saved since the app started, so that a Sync doesn't store an answer from before one
 * over it.
 */
@SingleIn(AppScope::class)
@Inject
internal class OptionSaves {

    /** Keeps a change from being stored between a Sync's look at [count] and its own write. */
    private val mutex = Mutex()

    @Volatile
    var count = 0
        private set

    /** Counts a change that AniList has, and stores it with [write]. */
    suspend fun record(write: suspend () -> Unit) = mutex.withLock {
        count++
        write()
    }

    /** Runs [write] if no change was saved since there were [countBefore], and gives whether it did. */
    suspend fun writeUnlessChanged(countBefore: Int, write: suspend () -> Unit): Boolean = mutex.withLock {
        (count == countBefore).also { unchanged -> if (unchanged) write() }
    }
}

private suspend fun ViewerWriteDao.store(viewerId: Int, option: ViewerOption) = when (option) {
    is ViewerOption.Titles -> setTitleLanguage(viewerId, option.language)
    is ViewerOption.Names -> setStaffNameLanguage(viewerId, option.language)
    is ViewerOption.Scores -> setScoreFormat(viewerId, option.format)
    is ViewerOption.AdultContent -> setDisplayAdultContent(viewerId, option.shown)
}
