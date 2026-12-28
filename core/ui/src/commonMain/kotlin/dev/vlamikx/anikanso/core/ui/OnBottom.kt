// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/** Reports where the lower edge of this is, on every layout and scroll. */
fun Modifier.onBottom(report: (Float) -> Unit): Modifier =
    onGloballyPositioned { report(it.positionInRoot().y + it.size.height) }
