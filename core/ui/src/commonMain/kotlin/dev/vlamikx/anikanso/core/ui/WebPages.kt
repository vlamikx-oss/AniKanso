// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.platform.UriHandler
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.runSuspendCatching

/**
 * Opens [url], unless the device has nothing that opens web pages, which isn't worth a crash. Android says so with an
 * `IllegalArgumentException`, and the desktop with whatever its launcher failed with.
 */
fun UriHandler.openIfPossible(url: String) {
    runSuspendCatching { openUri(url) }
        .onFailure { Logger.withTag("WebPages").w(it) { "Nothing here opens web pages" } }
}
