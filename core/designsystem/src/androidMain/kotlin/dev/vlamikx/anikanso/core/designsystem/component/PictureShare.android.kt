// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@Composable
internal actual fun rememberPictureShare(): PictureShare {
    val context = LocalContext.current
    return remember(context) { SharedPictures(context) }
}

internal actual val WholeWindow = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

/**
 * Opens Android's share sheet with a copy of the picture. The app that is picked may read that one file, through the
 * provider that the app's manifest declares.
 */
private class SharedPictures(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : PictureShare {
    override val copies = false

    override suspend fun share(picture: ByteArray, fileName: String): Boolean {
        val file = File(File(context.cacheDir, FOLDER), fileName)
        try {
            withContext(io) {
                file.parentFile?.mkdirs()
                file.writeBytes(picture)
            }
        } catch (_: IOException) {
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.$FOLDER", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(context.contentResolver.getType(uri) ?: "image/*")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The sheet shows the picture that is in the clip.
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, null))
        return true
    }
}

/** In the cache, as the provider's paths say, and at the end of the provider's name. */
private const val FOLDER = "shared-pictures"
