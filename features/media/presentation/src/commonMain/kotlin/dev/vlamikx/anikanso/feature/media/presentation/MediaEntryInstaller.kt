// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.media.api.MediaCharactersKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.media.api.MediaRecommendationsKey
import dev.vlamikx.anikanso.feature.media.api.MediaRelationsKey
import dev.vlamikx.anikanso.feature.media.api.MediaStaffKey
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds Media details and the whole lists of a title. Each takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class MediaEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<MediaKey> { key ->
            MediaRoute(
                messages = messages,
                mediaId = key.id,
                onBack = navigator::back,
                onOpen = navigator::navigate,
            )
        }
        entry<MediaCharactersKey> { WholeList(it.mediaId, MediaListKind.CHARACTERS, navigator) }
        entry<MediaStaffKey> { WholeList(it.mediaId, MediaListKind.STAFF, navigator) }
        entry<MediaRelationsKey> { WholeList(it.mediaId, MediaListKind.RELATIONS, navigator) }
        entry<MediaRecommendationsKey> { WholeList(it.mediaId, MediaListKind.RECOMMENDATIONS, navigator) }
    }

    @Composable
    private fun WholeList(mediaId: Int, kind: MediaListKind, navigator: Navigator) {
        MediaListRoute(messages, mediaId, kind, onBack = navigator::back, onOpen = navigator::navigate)
    }
}
