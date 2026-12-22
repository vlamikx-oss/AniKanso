// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.common.Cached
import kotlinx.coroutines.flow.Flow

/** The Charts, kept on the device. */
interface DiscoverRepository {

    /**
     * The start of [chart], for a row of the landing, in its order. What is stored shows at once, and a collection
     * fetches the Chart's first page when nothing is, when it is old, or with [refresh], for someone who asked for it.
     * Collect again to check again. A failure is an `AppError`.
     *
     * The row follows the title language and the adult content option of whoever uses the app. A Guest sees no adult media.
     */
    fun row(chart: Chart, refresh: Boolean = false): Flow<Cached<ChartTitles>>
}
