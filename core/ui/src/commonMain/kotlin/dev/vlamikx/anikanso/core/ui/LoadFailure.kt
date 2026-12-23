// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import dev.vlamikx.anikanso.core.common.AppError

/** Why something couldn't be loaded, in the terms the user is told (ADR-0073). [LoadFailureMessage] shows it. */
enum class LoadFailure {
    /** No connection, or no answer in time. */
    Offline,

    /** AniList is down, overloaded or switched off. */
    NotAnswering,

    /** Anything else, which has no words of its own. */
    Other,
    ;

    companion object {
        /** What to tell the user about [error], which a repository gave as its failure. */
        fun of(error: Throwable): LoadFailure = when (error) {
            // Exhaustive, so a new kind of `AppError` has to be placed here.
            is AppError -> when (error) {
                is AppError.Network -> Offline
                is AppError.NotAnswering -> NotAnswering
                is AppError.TokenRefused, is AppError.Unauthorized, is AppError.Validation -> Other
                is AppError.Http, is AppError.GraphQl, is AppError.NotFound, is AppError.Unknown -> Other
                is AppError.KeyringLocked -> Other
            }

            // A repository's failure is always an `AppError`, so this is a bug. Trying again is still harmless.
            else -> Other
        }
    }
}
