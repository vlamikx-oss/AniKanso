// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable

@Composable
internal actual fun PlatformLoginRoute(onClose: () -> Unit) = TokenLoginRoute(onClose)
