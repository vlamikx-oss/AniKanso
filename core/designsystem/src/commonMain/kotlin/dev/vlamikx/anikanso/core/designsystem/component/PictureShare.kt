// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

/** Hands a picture on to where the device takes pictures. */
internal interface PictureShare {
    /** Whether it goes to the clipboard, as on the desktop, and not to another app. */
    val copies: Boolean

    /** Hands on the [picture], an image file's content named [fileName], and returns whether that worked. */
    suspend fun share(picture: ByteArray, fileName: String): Boolean
}

@Composable
internal expect fun rememberPictureShare(): PictureShare

/** A dialog that takes the whole window, also behind the system's bars. */
internal expect val WholeWindow: DialogProperties
