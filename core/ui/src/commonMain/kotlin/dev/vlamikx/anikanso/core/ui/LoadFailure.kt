// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import dev.vlamikx.anikanso.core.common.AppError

/** Why something couldn't be loaded, in the terms the user is told. [LoadFailureMessage] shows it. */
enum class LoadFailure {
    /** No connection, or no answer in time. Trying again once the connection is back can help. */
    Network,

    /** The server answered with an error. Trying again a little later can help. */
    Server,

    /** What was asked for doesn't exist. Trying again won't make it appear, but it does no harm. */
    NotFound,

    /** Anything else. */
    Unknown,
    ;

    companion object {
        /** What to tell the user about [error], which a repository gave as its failure. */
        fun of(error: Throwable): LoadFailure = when (error) {
            // Exhaustive, so a new kind of `AppError` has to be placed here.
            is AppError -> when (error) {
                is AppError.Network -> Network
                is AppError.NotAnswering, is AppError.Http, is AppError.GraphQl -> Server
                is AppError.TokenRefused, is AppError.Unauthorized, is AppError.Validation -> Server
                is AppError.NotFound -> NotFound
                is AppError.Unknown -> Unknown
            }

            // A repository's failure is always an `AppError`, so this is a bug. Trying again is still harmless.
            else -> Unknown
        }
    }
}
