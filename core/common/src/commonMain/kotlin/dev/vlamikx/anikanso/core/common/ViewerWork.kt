// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

/**
 * Something that goes on for the Viewer without a screen, and has to end before their data is deleted: it could store
 * some of it again, or send it. Or something that is left outside the app, and has to go after that. Contribute one with
 * `@ContributesIntoSet`. `auth` ends them all at a logout, and before a different Viewer's login (ADR-0069).
 */
interface ViewerWork {

    /** Cancels what runs now, and returns once it has ended. */
    suspend fun cancelRunning() = Unit

    /** Stops what would run by itself later, such as a job of the system or a timer. */
    suspend fun stopScheduled() = Unit

    /** Takes back what the system still shows of theirs, such as notifications. Their data is deleted by now. */
    suspend fun clearShown() = Unit
}
