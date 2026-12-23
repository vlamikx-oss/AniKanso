// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import dev.vlamikx.anikanso.app.shared.loginRedirected

/**
 * Opened by the browser with AniList's redirect at the end of a login, such as `anikanso://auth#access_token=…`. It
 * shows nothing: it gives the address to the login that waits for it and brings [MainActivity] back.
 *
 * It isn't `MainActivity`, for two reasons. The Custom Tab is on top of that one, so the browser would open a second
 * one, without the screens the user had open. And the system keeps the intent that started an activity, which must
 * never hold a token. In the manifest it has no task affinity, so it never starts the task that `MainActivity` is in.
 */
class LoginRedirectActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == Intent.ACTION_VIEW) {
            intent.dataString?.let { uri -> loginRedirected((application as AniKansoApplication).graph, uri) }
        }
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                // The one already open, with the Custom Tab above it closed.
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
        )
        // Also removes the task this started, if any: the system keeps its intent, with the token, for as long as it.
        finishAndRemoveTask()
    }
}
