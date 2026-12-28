// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset

/** Makes something as wide as what is around it, which has a [margin] on both sides. */
fun Modifier.withoutMargins(margin: Dp): Modifier = layout { measurable, constraints ->
    val margins = 2 * margin.roundToPx()
    val strip = measurable.measure(constraints.offset(horizontal = margins))
    layout(strip.width - margins, strip.height) { strip.place(-margins / 2, 0) }
}
