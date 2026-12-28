// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.less_than
import dev.vlamikx.anikanso.core.resources.generated.resources.score_percent
import dev.vlamikx.anikanso.core.resources.generated.resources.thousands_separator
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// Numbers in the app's own words, as its dates are.

/** All of the digits of [count], which isn't negative, in groups of three, such as "125,312". */
@Composable
fun groupedCount(count: Int): String =
    count.toString().reversed().chunked(DIGITS_IN_GROUP).joinToString(stringResource(Res.string.thousands_separator))
        .reversed()

/** How much [part] is of [whole], such as "47%". What is something never rounds to nothing: it is "<1%". */
@Composable
fun shareInWords(part: Int, whole: Int): String {
    val percent = if (whole == 0) 0 else (part.toDouble() / whole * PERCENT).roundToInt()
    return if (percent == 0 && part > 0) {
        stringResource(Res.string.less_than, stringResource(Res.string.score_percent, 1))
    } else {
        stringResource(Res.string.score_percent, percent)
    }
}

private const val DIGITS_IN_GROUP = 3
private const val PERCENT = 100
