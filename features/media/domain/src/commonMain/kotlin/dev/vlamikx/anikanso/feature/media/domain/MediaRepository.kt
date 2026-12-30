// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.coroutines.flow.Flow

/** The pages of anime and manga. The data Layer implements it. */
interface MediaRepository {

    /**
     * The page of the media [mediaId], now and each time it changes on the device. A collection is a visit: it asks AniList
     * again when what the device has is a day old or missing, and with [refresh] in any case. A page that AniList doesn't
     * have fails with `AppError.NotFound`.
     */
    fun page(mediaId: Int, refresh: Boolean = false): Flow<Cached<MediaPage>>

    /** What the Library has of the media [mediaId], now and each time it changes. A Guest has nothing in it. */
    fun tracking(mediaId: Int): Flow<MediaTracking>

    /**
     * What the page of the media [mediaId] shows further down, with voice actors who speak [voiceActors], now and each
     * time it changes on the device. A collection asks AniList for all of it, in one request, when any of it is missing or a
     * week old, and with [refresh] in any case.
     */
    fun sections(mediaId: Int, voiceActors: VoiceActorLanguage, refresh: Boolean = false): Flow<Cached<MediaSections>>

    /**
     * The openings and endings of the anime [mediaId], now and each time they change on the device: the openings first, each
     * by number. A collection asks AnimeThemes.moe when they are missing or a week old, and with [refresh] in any case. A
     * manga has none, and nobody is asked. The media has to be stored, as it is once its [page] shows.
     */
    fun themeSongs(mediaId: Int, refresh: Boolean = false): Flow<Cached<List<ThemeSong>>>

    /**
     * The whole list [kind] of the media [mediaId], from its start: what the device has shows at once, and AniList is asked
     * for more at the end. The characters come with voice actors who speak [voiceActors]. After a refresh of the list,
     * also the one that opening it can cause, [onRefreshed] is called with null, or with why it failed.
     */
    fun list(
        mediaId: Int,
        kind: MediaListKind,
        voiceActors: VoiceActorLanguage,
        onRefreshed: (failure: Throwable?) -> Unit = {},
    ): Flow<PagingData<MediaListItem>>

    /** What the whole lists of the media [mediaId] need besides their items, now and each time it changes. */
    fun listContext(mediaId: Int): Flow<MediaListContext>
}
