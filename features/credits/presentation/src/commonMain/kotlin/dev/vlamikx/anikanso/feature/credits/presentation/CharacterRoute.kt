// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.not_on_anilist
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.job
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.openIfPossible
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.vlamikx.anikanso.core.ui.rememberShareLink
import dev.vlamikx.anikanso.core.ui.shareOrCopy
import dev.vlamikx.anikanso.feature.library.api.EditEntryKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/** Connects the page of [characterId] to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun CharacterRoute(
    messages: AppMessages,
    characterId: Int,
    onBack: () -> Unit,
    onOpen: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Kept with the place on the page, for when Android ends the app in the background and starts it again.
    var tab by rememberSaveable { mutableStateOf(CharacterTab.Info) }
    val viewModel = assistedMetroViewModel<CharacterViewModel, CharacterViewModel.Factory> { create(characterId, tab) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    SideEffect { tab = state.tab }
    val media = viewModel.media.collectAsLazyPagingItems()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val shareLink = rememberShareLink()

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is CharacterSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(CharacterEvent.Refresh)
                    },
                )

            CharacterSideEffect.GoneFromAniList ->
                messages.post(
                    AppMessage(
                        text = MessageText.Plain(Res.string.not_on_anilist),
                        owner = viewModel.job,
                        replacesSameText = true,
                    ),
                )

            is CharacterSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)

            is CharacterSideEffect.ShareLink -> clipboard.shareOrCopy(sideEffect.url, shareLink, messages)

            is CharacterSideEffect.OpenMedia -> onOpen(MediaKey(sideEffect.mediaId))

            is CharacterSideEffect.OpenEditEntry -> onOpen(EditEntryKey(sideEffect.mediaId))

            CharacterSideEffect.GoBack -> onBack()
        }
    }

    CharacterScreen(
        media = media,
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        canShare = shareLink != null,
    )
}
