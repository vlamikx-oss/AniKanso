// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key

/** Android names a key after its place on the keyboard, whatever the layout types with it, so it needs no mapping. */
internal actual fun KeyEvent.shortcutKey(): Key = key
