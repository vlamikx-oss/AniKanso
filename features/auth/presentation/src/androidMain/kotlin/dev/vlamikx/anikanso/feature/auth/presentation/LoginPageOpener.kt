// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import android.content.ActivityNotFoundException
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

/**
 * Opens AniList's page, whose URL it is given, on top of the app: in a Custom Tab, or the browser itself when it has none.
 * Returns false when nothing could open it.
 */
@Composable
internal fun rememberLoginPageOpener(): (url: String) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { url ->
            try {
                CustomTabsIntent.Builder().build().launchUrl(context, url.toUri())
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }
}
