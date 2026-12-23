// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.api

/** Takes the address AniList sends the browser to at the end of a login, from the platform that was opened with it. */
interface LoginRedirects {

    /**
     * Gives [uri] to the login that waits for one, and drops it when none does. Any app can open such an address, so
     * the login decides whether it is an answer to its own question. [uri] may hold a token: never log it.
     */
    fun arrived(uri: String)
}
