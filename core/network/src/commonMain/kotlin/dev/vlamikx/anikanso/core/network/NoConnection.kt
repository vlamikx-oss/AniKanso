// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

/**
 * Whether this failure means the request never reached the server: no connection, a name that can't be resolved, no
 * route, a connection refused. Sending it again a second later rarely helps.
 *
 * The exceptions are platform types, so each target says which they are. Both targets use OkHttp (ADR-0031).
 */
internal expect fun Throwable.meansNoConnection(): Boolean

/** Whether this failure means that connecting, or waiting for the answer, took too long. */
internal expect fun Throwable.meansTimeout(): Boolean
