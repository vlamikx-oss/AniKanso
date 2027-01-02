// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

/**
 * One Feature's part of a Sync. The `data` Layer that owns the tables contributes it with `@ContributesIntoSet`, and
 * the Sync runner in the Composition root runs them all, one after another (ADR-0067).
 */
interface SyncStep {

    /**
     * When it runs: the lowest first. The Outbox is 10, the Viewer 20, the Library 30, the airing schedule 40, the
     * notifications 50 and the Favourites 60.
     */
    val order: Int

    /** Fetches what this step keeps on the device and stores it. */
    suspend fun run(context: SyncContext): SyncOutcome
}

/** What a [SyncStep] knows about the Sync it is part of. */
data class SyncContext(
    /** Whose data to sync. */
    val viewerId: Int,
    /** Whether a person started it, with a pull-to-refresh or "Sync now", and waits for it. */
    val startedByPerson: Boolean,
    /** Whether it's the first one after a login. A Viewer whose Session lapsed may still have their data on the device. */
    val firstAfterLogin: Boolean,
    /** Whether to fetch everything, and not only what changed since the last Sync. */
    val full: Boolean,
) {
    /**
     * The lane to send in, unless what the step fetches can always wait: someone waits for a person's Sync and for the
     * first one after a login.
     */
    val lane: Lane get() = if (startedByPerson || firstAfterLogin) Lane.Now else Lane.Later
}

/** How a [SyncStep], or a whole Sync, ended. */
sealed interface SyncOutcome {

    data object Done : SyncOutcome

    /** AniList, or the app, couldn't do what was asked, for [cause]. The other steps still run. */
    data class Rejected(val cause: AppError) : SyncOutcome

    /** Nothing can be fetched now, for [reason], so the Sync stops. A later one may succeed. */
    data class TemporaryFailure(val reason: Reason) : SyncOutcome {
        enum class Reason { Offline, NotAnswering }
    }

    /** AniList no longer accepts the Viewer's token, so the Sync stops. Only a new login helps. */
    data object TokenRefused : SyncOutcome
}

/** What a request's failure means for the [SyncStep] that sent it. */
fun Throwable.toSyncOutcome(): SyncOutcome = when (this) {
    is AppError.Network -> SyncOutcome.TemporaryFailure(SyncOutcome.TemporaryFailure.Reason.Offline)
    is AppError.NotAnswering -> SyncOutcome.TemporaryFailure(SyncOutcome.TemporaryFailure.Reason.NotAnswering)
    is AppError.TokenRefused -> SyncOutcome.TokenRefused
    is AppError -> SyncOutcome.Rejected(this)
    else -> SyncOutcome.Rejected(AppError.Unknown(this))
}
