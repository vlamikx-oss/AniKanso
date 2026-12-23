// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

// `ConnectException` covers "Network is unreachable" and "Connection refused". Same as on desktop.
internal actual fun Throwable.meansNoConnection(): Boolean =
    this is UnknownHostException || this is NoRouteToHostException || this is ConnectException

internal actual fun Throwable.meansTimeout(): Boolean = this is SocketTimeoutException
