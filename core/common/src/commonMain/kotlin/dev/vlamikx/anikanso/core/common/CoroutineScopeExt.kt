// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.job

/** Cancels everything that was launched in this scope, and returns once it has ended. The scope can be used again. */
suspend fun CoroutineScope.cancelChildrenAndJoin() {
    coroutineContext.cancelChildren()
    coroutineContext.job.children.forEach { it.join() }
}
