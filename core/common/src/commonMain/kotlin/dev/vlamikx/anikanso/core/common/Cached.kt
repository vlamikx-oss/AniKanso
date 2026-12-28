// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

/**
 * What there is to show of a value that is cached on the device and refreshed from the server. A repository gives out
 * a flow of these, which `core:database`'s `cached` makes for a row in Room.
 */
sealed interface Cached<out T> {
    /** Nothing is stored yet, and it's being fetched: a spinner. */
    data object Loading : Cached<Nothing>

    /**
     * The stored [value]. [refreshing] is true while a newer one is fetched. When that failed, [failure] says why, and
     * the value stays.
     */
    data class Content<T>(val value: T, val refreshing: Boolean, val failure: Throwable? = null) : Cached<T>

    /** Nothing is stored, and fetching it failed with [failure], an [AppError]. */
    data class Failed(val failure: Throwable) : Cached<Nothing>
}

/** The same state with [transform] applied to its value, if it has one. */
inline fun <T, R> Cached<T>.mapValue(transform: (T) -> R): Cached<R> = when (this) {
    Cached.Loading -> Cached.Loading
    is Cached.Content -> Cached.Content(transform(value), refreshing, failure)
    is Cached.Failed -> this
}

/** Why the last fetch failed, if it did, whether or not there is a value to show. */
fun Cached<*>.failureOrNull(): Throwable? = when (this) {
    Cached.Loading -> null
    is Cached.Content -> failure
    is Cached.Failed -> failure
}
