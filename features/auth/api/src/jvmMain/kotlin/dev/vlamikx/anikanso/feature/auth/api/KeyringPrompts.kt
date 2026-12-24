// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.api

/** The desktop's own windows that ask to unlock the keyring. They wait for the app's window, which would cover them. */
interface KeyringPrompts {

    /** Lets the prompts open from now on. The desktop shell calls it once its window has the focus. */
    fun onWindowFocused()
}
