// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.coroutines.flow.Flow

/** The Charts, kept on the device, and the type of media that Discover shows. */
interface DiscoverRepository {

    /** The type the landing shows, which stays until someone picks the other one: anime at first. */
    val shownType: Flow<MediaType>

    /** Keeps [type] as the [shownType]. A failure is an `AppError`, and the type stays what it was. */
    suspend fun setShownType(type: MediaType): Result<Unit>

    /** The language to show titles in: the Viewer's, or a Guest's. */
    val titleLanguage: Flow<TitleLanguage>

    /**
     * The titles of [row], in order. What is stored shows at once, and a collection fetches the first page of the list
     * behind the row when nothing is, when it is old, or with [refresh], for someone who asked for it. Collect again to
     * check again. A failure is an `AppError`.
     *
     * The row follows the title language and the adult content option of whoever uses the app. A Guest sees no adult
     * media. The rows of a Season follow the date, as it is when they are collected.
     */
    fun row(row: LandingRow, refresh: Boolean = false): Flow<Cached<RowTitles>>

    /**
     * All of [chart], a page at a time. It opens on what its row on the landing has stored, and fetches as the row does.
     * [onRefreshed] is told each time a fetch of its first page is over, with the `AppError` if that failed, or null if
     * it went well or was cancelled.
     */
    fun chart(chart: Chart, onRefreshed: (failure: Throwable?) -> Unit = {}): Flow<PagingData<RankedTitle>>
}
