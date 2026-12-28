// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.count_millions
import dev.vlamikx.anikanso.core.resources.generated.resources.count_thousands
import dev.vlamikx.anikanso.core.resources.generated.resources.score_decimal
import org.jetbrains.compose.resources.stringResource

/** [count] in two or three digits, rounded down: "950", "3.6k", "125k" or "1.2M". */
@Composable
fun compactCount(count: Int): String = when {
    count < THOUSAND -> count.toString()
    count < MILLION -> stringResource(Res.string.count_thousands, shortened(count, THOUSAND))
    else -> stringResource(Res.string.count_millions, shortened(count, MILLION))
}

/** How many times [unit] is in [count], with one decimal below ten unless that is a zero. */
@Composable
private fun shortened(count: Int, unit: Int): String {
    val whole = count / unit
    val tenths = count % unit / (unit / TENTHS)
    return if (whole >= TENTHS || tenths == 0) {
        whole.toString()
    } else {
        stringResource(Res.string.score_decimal, whole, tenths)
    }
}

private const val THOUSAND = 1_000
private const val MILLION = 1_000_000
private const val TENTHS = 10
