// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.platform.ClipEntry

/** A clipboard entry holding [text], for `LocalClipboard`. Each platform builds it from its own clipboard type. */
expect fun plainTextClipEntry(text: String): ClipEntry
