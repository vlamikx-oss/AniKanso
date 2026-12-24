// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.runSuspendCatching

/** A clipboard entry holding [text], for `LocalClipboard`. Each platform builds it from its own clipboard type. */
expect fun plainTextClipEntry(text: String): ClipEntry

/** Whether the system itself says that something was copied, as Android does since 13. The app stays quiet then. */
expect val systemConfirmsCopies: Boolean

/**
 * Copies [text], and gives whether that worked. Another app can be holding the desktop's clipboard, which isn't worth a
 * crash.
 */
suspend fun Clipboard.copyIfPossible(text: String): Boolean =
    runSuspendCatching { setClipEntry(plainTextClipEntry(text)) }
        .onFailure { Logger.withTag("Clipboard").w(it) { "The clipboard didn't take the text" } }
        .isSuccess
