// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler

/** Opens links outside the app, those of AniList that this app claims included. */
@Composable
internal fun rememberUriHandler(): UriHandler {
    val context = LocalContext.current
    val platform = LocalUriHandler.current
    return remember(context, platform) { OutsideUriHandler(context, platform) }
}

/**
 * Once the user lets AniKanso open anilist.co's links, Android would give it "Open on AniList" too, and the page would only
 * open itself. So those links ask for the browser. [platform] opens the rest, in another app where one claims them.
 */
private class OutsideUriHandler(private val context: Context, private val platform: UriHandler) : UriHandler {

    override fun openUri(uri: String) {
        if (aniListPath(uri) == null) {
            platform.openUri(uri)
        } else {
            // Android looks for an app that opens any web page at all, and gives that one the link.
            val anyPage = Intent(Intent.ACTION_VIEW, Uri.fromParts("https", "", null))
                .addCategory(Intent.CATEGORY_BROWSABLE)
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply { selector = anyPage })
        }
    }
}
