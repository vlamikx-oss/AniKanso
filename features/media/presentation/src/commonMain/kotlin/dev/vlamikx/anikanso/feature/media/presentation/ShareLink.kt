// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable

/** Offers a link to the device's other apps, or null where the system has no way to share, as on the desktop. */
@Composable
internal expect fun rememberShareLink(): ((url: String) -> Unit)?
