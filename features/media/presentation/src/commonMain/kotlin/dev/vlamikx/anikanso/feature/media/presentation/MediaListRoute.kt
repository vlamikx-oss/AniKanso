// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.vlamikx.anikanso.feature.credits.api.CharacterKey
import dev.vlamikx.anikanso.feature.library.api.EditEntryKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/** Connects the whole list [kind] of the title [mediaId] to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun MediaListRoute(
    messages: AppMessages,
    mediaId: Int,
    kind: MediaListKind,
    onBack: () -> Unit,
    onOpen: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MediaListViewModel =
        assistedMetroViewModel<MediaListViewModel, MediaListViewModel.Factory> { create(mediaId, kind) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            MediaListSideEffect.ReloadItems -> items.refresh()

            is MediaListSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(MediaListEvent.Refresh)
                    },
                )

            is MediaListSideEffect.OpenMedia -> onOpen(MediaKey(sideEffect.mediaId))

            is MediaListSideEffect.OpenCharacter -> onOpen(CharacterKey(sideEffect.characterId))

            is MediaListSideEffect.OpenEditEntry -> onOpen(EditEntryKey(sideEffect.mediaId))

            MediaListSideEffect.OpenSettings -> onOpen(SettingsKey)

            MediaListSideEffect.GoBack -> onBack()
        }
    }

    MediaListScreen(items = items, state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
