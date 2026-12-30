// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/**
 * Runs what it is given in [scope], some of it a virtual second late. So two queries that start together end in
 * either order, as on real threads, and in the same one each time for the same [seed].
 */
internal class UnevenDispatcher(private val scope: CoroutineScope, seed: Int) : CoroutineDispatcher() {
    private val random = Random(seed)

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        scope.launch {
            if (random.nextInt(ONE_IN) == 0) delay(1.seconds)
            block.run()
        }
    }
}

/** One piece in this many is late. */
private const val ONE_IN = 8
