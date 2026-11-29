// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * The coroutine dispatchers. Code that has to pick one takes this from the dependency graph instead of naming
 * `Dispatchers.IO` or `Dispatchers.Default`, so a test can run everything on a dispatcher it controls.
 */
interface DispatcherProvider {
    /** For work that touches the UI. */
    val main: CoroutineDispatcher

    /** For work that keeps a processor busy, such as sorting or parsing. */
    val default: CoroutineDispatcher

    /** For work that mostly waits: files, the database, the network. */
    val io: CoroutineDispatcher
}

/** The real dispatchers. */
@Suppress("InjectDispatcher") // The one place that names them: everything else gets them through DispatcherProvider.
object DefaultDispatcherProvider : DispatcherProvider {
    override val main: CoroutineDispatcher get() = Dispatchers.Main
    override val default: CoroutineDispatcher get() = Dispatchers.Default
    override val io: CoroutineDispatcher get() = Dispatchers.IO
}
