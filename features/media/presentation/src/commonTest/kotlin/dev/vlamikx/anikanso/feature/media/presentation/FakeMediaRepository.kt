// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaTracking
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart

/** Gives what the test sends to [page] and to [sections], and records what the ViewModel asked for. */
internal class FakeMediaRepository : MediaRepository {

    val page = MutableSharedFlow<Cached<MediaPage>>(replay = 1)

    /** One for each time [page] was collected: of which title, and whether that was a refresh. */
    val loads = mutableListOf<Pair<Int, Boolean>>()

    override fun page(mediaId: Int, refresh: Boolean): Flow<Cached<MediaPage>> =
        page.onStart { loads += mediaId to refresh }

    /** What the Library has of the title: nothing, at first. */
    val tracking = MutableStateFlow(MediaTracking(entry = null, isFetched = true))

    override fun tracking(mediaId: Int): Flow<MediaTracking> = tracking

    val sections = MutableSharedFlow<Cached<MediaSections>>(replay = 1)

    /** One for each time [sections] was collected: with voice actors of which language, and whether that was a refresh. */
    val sectionLoads = mutableListOf<Pair<VoiceActorLanguage, Boolean>>()

    override fun sections(
        mediaId: Int,
        voiceActors: VoiceActorLanguage,
        refresh: Boolean,
    ): Flow<Cached<MediaSections>> = sections.onStart { sectionLoads += voiceActors to refresh }

    val themeSongs = MutableSharedFlow<Cached<List<ThemeSong>>>(replay = 1)

    /** One for each time [themeSongs] was collected: whether that was a refresh. */
    val themeSongLoads = mutableListOf<Boolean>()

    override fun themeSongs(mediaId: Int, refresh: Boolean): Flow<Cached<List<ThemeSong>>> =
        themeSongs.onStart { themeSongLoads += refresh }

    /** The items that each whole list gives. */
    val lists = mutableMapOf<MediaListKind, Flow<PagingData<MediaListItem>>>()

    /** One for each time a whole list was opened: which one, and with voice actors of which language. */
    val listLoads = mutableListOf<Pair<MediaListKind, VoiceActorLanguage>>()

    /** Tells the last list that was opened how its refresh ended. */
    var onListRefreshed: (Throwable?) -> Unit = {}

    override fun list(
        mediaId: Int,
        kind: MediaListKind,
        voiceActors: VoiceActorLanguage,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<MediaListItem>> {
        listLoads += kind to voiceActors
        onListRefreshed = onRefreshed
        return lists.getValue(kind)
    }

    val listContext = MutableSharedFlow<MediaListContext>(replay = 1)

    override fun listContext(mediaId: Int): Flow<MediaListContext> = listContext
}
