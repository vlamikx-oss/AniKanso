// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Opens Android's share sheet, which is there even when no app takes the link. */
@Composable
internal actual fun rememberShareLink(): ((url: String) -> Unit)? {
    val context = LocalContext.current
    return remember(context) {
        { url ->
            val link = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
            context.startActivity(Intent.createChooser(link, null))
        }
    }
}
